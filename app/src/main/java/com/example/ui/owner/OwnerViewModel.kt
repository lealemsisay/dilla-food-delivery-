package com.example.ui.owner

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwiftDropRepository
import com.example.data.firebase.AuthUser
import com.example.data.firebase.MenuItemDoc
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.OwnerOrderTransition
import com.example.data.firebase.OwnerValidators
import com.example.data.firebase.RestaurantDoc
import com.example.data.firebase.RestaurantOwnerRepository
import com.example.data.firebase.UserProfileDoc
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OwnerTab(val label: String) {
    OVERVIEW("Overview"),
    MENU("Menu"),
    ORDERS("Orders"),
    PROFILE("Profile"),
}

data class OwnerUiState(
    val activeTab: OwnerTab = OwnerTab.OVERVIEW,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val restaurants: List<RestaurantDoc> = emptyList(),
    val selectedRestaurantId: String? = null,
    val menuItems: List<MenuItemDoc> = emptyList(),
    val menuMediaBytes: Map<String, ByteArray> = emptyMap(),
    val orders: List<OrderDoc> = emptyList(),
    val ordersShowHistory: Boolean = false,
    val userProfile: UserProfileDoc? = null,
    val showAccountSheet: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
) {
    val activeRestaurant: RestaurantDoc?
        get() = selectedRestaurantId?.let { id -> restaurants.firstOrNull { it.id == id } }
            ?: restaurants.firstOrNull()

    val incomingOrders: List<OrderDoc>
        get() = orders.filter { it.status != "DELIVERED" && it.status != "CANCELLED" }

    val historyOrders: List<OrderDoc>
        get() = orders.filter { it.status == "DELIVERED" || it.status == "CANCELLED" }

    val availableMenuCount: Int
        get() = menuItems.count { it.available }
}

private data class OwnerLocalState(
    val activeTab: OwnerTab = OwnerTab.OVERVIEW,
    val selectedRestaurantId: String? = null,
    val isSaving: Boolean = false,
    val ordersShowHistory: Boolean = false,
    val showAccountSheet: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerViewModel(
    private val ownerRepository: RestaurantOwnerRepository,
    private val swiftDropRepository: SwiftDropRepository,
    val currentUser: AuthUser,
) : ViewModel() {

    private val local = MutableStateFlow(OwnerLocalState())

    private val restaurantsFlow = ownerRepository.observeOwnedRestaurants(currentUser.uid).map { res ->
        res.onFailure { err ->
            local.update { it.copy(errorMessage = err.message ?: "Failed to load restaurants") }
        }
        res.getOrDefault(emptyList()) to true
    }

    private val activeRestaurantIdFlow = combine(local, restaurantsFlow) { loc, (list, _) ->
        loc.selectedRestaurantId?.takeIf { id -> list.any { it.id == id } } ?: list.firstOrNull()?.id
    }

    private val menuItemsFlow = activeRestaurantIdFlow.flatMapLatest { restId ->
        if (restId.isNullOrBlank()) flowOf(emptyList())
        else ownerRepository.observeMenuItems(restId).map { res ->
            res.onFailure { err ->
                local.update { it.copy(snackbarMessage = "Menu load error: ${err.message}") }
            }
            res.getOrDefault(emptyList())
        }
    }

    private val menuMediaFlow = activeRestaurantIdFlow.flatMapLatest { restId ->
        if (restId.isNullOrBlank()) flowOf(emptyMap())
        else ownerRepository.observeMenuItemMedia(restId).map { it.getOrDefault(emptyMap()) }
    }

    private val ordersFlow = ownerRepository.observeRestaurantOrders(currentUser.uid).map { res ->
        res.onFailure { err ->
            local.update { it.copy(snackbarMessage = "Orders load error: ${err.message}") }
        }
        res.getOrDefault(emptyList())
    }

    private val profileFlow = swiftDropRepository.observeUserProfile(currentUser.uid).map { it.getOrNull() }

    val uiState: StateFlow<OwnerUiState> = combine(
        local,
        restaurantsFlow,
        combine(menuItemsFlow, menuMediaFlow) { items, media -> items to media },
        ordersFlow,
        profileFlow,
    ) { loc, (restaurants, loaded), (items, media), orders, profile ->
        OwnerUiState(
            activeTab = loc.activeTab,
            isLoading = !loaded,
            isSaving = loc.isSaving,
            restaurants = restaurants,
            selectedRestaurantId = loc.selectedRestaurantId ?: restaurants.firstOrNull()?.id,
            menuItems = items,
            menuMediaBytes = media,
            orders = orders,
            ordersShowHistory = loc.ordersShowHistory,
            userProfile = profile,
            showAccountSheet = loc.showAccountSheet,
            snackbarMessage = loc.snackbarMessage,
            errorMessage = loc.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OwnerUiState(),
    )

    fun selectTab(tab: OwnerTab) = local.update { it.copy(activeTab = tab) }
    fun selectRestaurant(restaurantId: String) = local.update { it.copy(selectedRestaurantId = restaurantId) }
    fun setOrdersShowHistory(showHistory: Boolean) = local.update { it.copy(ordersShowHistory = showHistory) }
    fun toggleAccountSheet(show: Boolean) = local.update { it.copy(showAccountSheet = show) }
    fun clearMessage() = local.update { it.copy(snackbarMessage = null) }

    fun saveRestaurantProfile(
        name: String,
        category: String,
        tagline: String,
        etaRaw: String,
        deliveryFeeRaw: String,
        open: Boolean,
        imageUrl: String?,
    ) {
        val restaurant = uiState.value.activeRestaurant ?: return
        val eta = etaRaw.trim().toIntOrNull()?.coerceIn(1, 180)
        val feeCents = OwnerValidators.parsePriceCents(deliveryFeeRaw)
        if (name.isBlank() || eta == null || feeCents == null) {
            local.update { it.copy(snackbarMessage = "Enter a valid name, ETA (1–180 min), and delivery fee.") }
            return
        }
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = ownerRepository.updateRestaurantProfile(
                restaurant = restaurant,
                name = name,
                category = category,
                tagline = tagline,
                etaMinutes = eta,
                deliveryFeeCents = feeCents,
                open = open,
                imageUrl = imageUrl,
            )
            local.update {
                it.copy(
                    isSaving = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Restaurant profile updated" },
                        onFailure = { err -> err.message ?: "Update failed" },
                    ),
                )
            }
        }
    }

    fun toggleRestaurantOpen(open: Boolean) {
        val restaurant = uiState.value.activeRestaurant ?: return
        saveRestaurantProfile(
            name = restaurant.name,
            category = restaurant.category,
            tagline = restaurant.tagline,
            etaRaw = restaurant.etaMinutes.toString(),
            deliveryFeeRaw = String.format(java.util.Locale.US, "%.2f", restaurant.deliveryFeeCents / 100.0),
            open = open,
            imageUrl = restaurant.imageUrl,
        )
    }

    fun saveMenuItem(
        editingItem: MenuItemDoc?,
        name: String,
        description: String,
        priceRaw: String,
        available: Boolean,
        imageUrl: String?,
        pickedImageUri: Uri?,
    ) {
        val restaurant = uiState.value.activeRestaurant ?: return
        val priceCents = OwnerValidators.parsePriceCents(priceRaw)
        if (name.isBlank() || priceCents == null) {
            local.update { it.copy(snackbarMessage = "Enter a valid dish name and price.") }
            return
        }
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = if (editingItem == null) {
                ownerRepository.createMenuItem(
                    restaurant = restaurant,
                    name = name,
                    description = description,
                    priceCents = priceCents,
                    available = available,
                    imageUrl = imageUrl,
                ).map { newId ->
                    MenuItemDoc(
                        id = newId,
                        restaurantId = restaurant.id,
                        ownerId = currentUser.uid,
                        name = name,
                    )
                }
            } else {
                ownerRepository.updateMenuItem(
                    item = editingItem,
                    name = name,
                    description = description,
                    priceCents = priceCents,
                    available = available,
                    imageUrl = imageUrl,
                ).map { editingItem }
            }

            var message = res.fold(
                onSuccess = { if (editingItem == null) "Menu item created" else "Menu item updated" },
                onFailure = { err -> err.message ?: "Failed to save menu item" },
            )

            val savedItem = res.getOrNull()
            if (savedItem != null && pickedImageUri != null) {
                val imgRes = ownerRepository.uploadMenuItemImage(savedItem, pickedImageUri)
                if (imgRes.isFailure) {
                    message = "Dish saved, but image upload failed: ${imgRes.exceptionOrNull()?.message}"
                } else {
                    message = "$message with photo"
                }
            }

            local.update { it.copy(isSaving = false, snackbarMessage = message) }
        }
    }

    fun toggleMenuItemAvailability(item: MenuItemDoc, available: Boolean) {
        viewModelScope.launch {
            val res = ownerRepository.toggleMenuItemAvailability(item, available)
            res.onFailure { err ->
                local.update { it.copy(snackbarMessage = err.message ?: "Could not update availability") }
            }
        }
    }

    fun deleteMenuItem(item: MenuItemDoc) {
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = ownerRepository.deleteMenuItem(item)
            local.update {
                it.copy(
                    isSaving = false,
                    snackbarMessage = res.fold(
                        onSuccess = { "Deleted ${item.name}" },
                        onFailure = { err -> err.message ?: "Delete failed" },
                    ),
                )
            }
        }
    }

    fun uploadMenuItemPhoto(item: MenuItemDoc, sourceUri: Uri) {
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = ownerRepository.uploadMenuItemImage(item, sourceUri)
            local.update {
                it.copy(
                    isSaving = false,
                    snackbarMessage = res.fold(
                        onSuccess = { "Food image uploaded free via Firestore" },
                        onFailure = { err -> err.message ?: "Image upload failed" },
                    ),
                )
            }
        }
    }

    fun transitionOrder(order: OrderDoc, transition: OwnerOrderTransition) {
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = ownerRepository.updateOrderStatus(order, transition)
            local.update {
                it.copy(
                    isSaving = false,
                    snackbarMessage = res.fold(
                        onSuccess = { "Order ${order.orderNumber} updated to ${transition.status}" },
                        onFailure = { err -> err.message ?: "Status update failed" },
                    ),
                )
            }
        }
    }

    class Factory(
        private val ownerRepository: RestaurantOwnerRepository,
        private val swiftDropRepository: SwiftDropRepository,
        private val currentUser: AuthUser,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OwnerViewModel(ownerRepository, swiftDropRepository, currentUser) as T
        }
    }
}
