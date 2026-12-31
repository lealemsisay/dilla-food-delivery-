package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwiftDropRepository
import com.example.data.db.CartItemEntity
import com.example.data.db.DeliveryOrderEntity
import com.example.data.db.OrderStatus
import com.example.data.db.SavedAddressEntity
import com.example.data.firebase.AuthUser
import com.example.data.firebase.ConnectivityObserver
import com.example.data.firebase.SyncSnapshot
import com.example.data.firebase.SyncStatus
import com.example.data.firebase.UserProfileDoc
import com.example.data.model.CartPriceBreakdown
import com.example.data.model.DeliveryCatalog
import com.example.data.model.DeliveryCategory
import com.example.data.model.MenuItem
import com.example.data.model.OrderCalculator
import com.example.data.model.ParcelSize
import com.example.data.model.ParcelSpeed
import com.example.data.model.Vendor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SwiftTab(val label: String) {
    DISCOVER("Discover"),
    PARCEL("Parcel"),
    ORDERS("Orders"),
    CART("Cart"),
}

data class PendingCartSwitch(
    val vendor: Vendor,
    val item: MenuItem,
    val note: String,
)

data class SwiftUiState(
    val activeTab: SwiftTab = SwiftTab.DISCOVER,
    val selectedVendorId: String? = null,
    val selectedOrderId: Long? = null,
    val showAddressSheet: Boolean = false,
    val showAccountSheet: Boolean = false,
    val searchQuery: String = "",
    val selectedCategory: DeliveryCategory = DeliveryCategory.ALL,
    val favoritesOnly: Boolean = false,
    val ordersFilterActive: Boolean = true,
    val promoInput: String = "",
    val tipCents: Int = 200,
    val dropoffNote: String = "",
    val cartItems: List<CartItemEntity> = emptyList(),
    val orders: List<DeliveryOrderEntity> = emptyList(),
    val addresses: List<SavedAddressEntity> = emptyList(),
    val favoriteVendorIds: Set<String> = emptySet(),
    val pendingCartSwitch: PendingCartSwitch? = null,
    val snackbarMessage: String? = null,
    val userProfile: UserProfileDoc? = null,
    val syncSnapshot: SyncSnapshot = SyncSnapshot(),
    val pendingSyncCount: Int = 0,
    val profilePhotoBytes: ByteArray? = null,
    val profilePhotoSaving: Boolean = false,
) {
    val activeAddress: SavedAddressEntity?
        get() = addresses.firstOrNull { it.isDefault } ?: addresses.firstOrNull()

    val selectedVendor: Vendor?
        get() = selectedVendorId?.let { DeliveryCatalog.vendorById(it) }

    val selectedOrder: DeliveryOrderEntity?
        get() = selectedOrderId?.let { id -> orders.firstOrNull { it.id == id } }

    val cartItemCount: Int
        get() = cartItems.sumOf { it.quantity }

    val cartVendor: Vendor?
        get() = cartItems.firstOrNull()?.vendorId?.let { DeliveryCatalog.vendorById(it) }

    val priceBreakdown: CartPriceBreakdown
        get() = OrderCalculator.calculateCartTotals(
            items = cartItems,
            baseDeliveryFeeCents = cartVendor?.deliveryFeeCents ?: 0,
            promoRaw = promoInput,
            tipCents = tipCents,
        )

    val filteredVendors: List<Vendor>
        get() = DeliveryCatalog.vendors.filter { vendor ->
            val matchesCat = selectedCategory == DeliveryCategory.ALL || vendor.category == selectedCategory
            val matchesFav = !favoritesOnly || favoriteVendorIds.contains(vendor.id)
            val matchesQuery = searchQuery.isBlank() ||
                vendor.name.contains(searchQuery, ignoreCase = true) ||
                vendor.tagline.contains(searchQuery, ignoreCase = true) ||
                vendor.menu.any { it.name.contains(searchQuery, ignoreCase = true) }
            matchesCat && matchesFav && matchesQuery
        }

    val activeOrders: List<DeliveryOrderEntity>
        get() = orders.filter { it.status != OrderStatus.DELIVERED && it.status != OrderStatus.CANCELLED }

    val pastOrders: List<DeliveryOrderEntity>
        get() = orders.filter { it.status == OrderStatus.DELIVERED || it.status == OrderStatus.CANCELLED }
}

private data class LocalNavState(
    val activeTab: SwiftTab = SwiftTab.DISCOVER,
    val selectedVendorId: String? = null,
    val selectedOrderId: Long? = null,
    val showAddressSheet: Boolean = false,
    val showAccountSheet: Boolean = false,
    val searchQuery: String = "",
    val selectedCategory: DeliveryCategory = DeliveryCategory.ALL,
    val favoritesOnly: Boolean = false,
    val ordersFilterActive: Boolean = true,
    val promoInput: String = "",
    val tipCents: Int = 200,
    val dropoffNote: String = "",
    val pendingCartSwitch: PendingCartSwitch? = null,
    val snackbarMessage: String? = null,
    val profilePhotoBytes: ByteArray? = null,
    val profilePhotoSaving: Boolean = false,
)

private data class CloudUiBundle(
    val profile: UserProfileDoc? = null,
    val syncSnapshot: SyncSnapshot = SyncSnapshot(),
    val pendingCount: Int = 0,
)

class SwiftDropViewModel(
    private val repository: SwiftDropRepository,
    val currentUser: AuthUser? = null,
    private val connectivityObserver: ConnectivityObserver? = null,
) : ViewModel() {

    private val ownerUid: String = currentUser?.uid.orEmpty()
    private val local = MutableStateFlow(LocalNavState())

    private val profileFlow: Flow<UserProfileDoc?> =
        if (ownerUid.isNotBlank()) {
            repository.observeUserProfile(ownerUid).map { result ->
                result.onFailure { err ->
                    local.update { it.copy(snackbarMessage = "Profile sync warning: ${err.message ?: "unavailable"}") }
                }
                result.getOrNull()
            }
        } else {
            flowOf(null)
        }

    private val syncFlow: Flow<SyncSnapshot> =
        repository.syncState ?: flowOf(
            SyncSnapshot(
                status = if (connectivityObserver?.isOnline?.value != false) SyncStatus.SYNCED else SyncStatus.OFFLINE,
                isOnline = connectivityObserver?.isOnline?.value != false,
            ),
        )

    private val cloudBundleFlow: Flow<CloudUiBundle> = combine(
        profileFlow,
        syncFlow,
        repository.pendingSyncCountFlow,
    ) { profile, sync, pending ->
        CloudUiBundle(
            profile = profile,
            syncSnapshot = sync.copy(pendingCount = pending),
            pendingCount = pending,
        )
    }

    init {
        if (ownerUid.isNotBlank()) {
            val cached = repository.loadLocalProfilePhotoBytes(ownerUid)
            if (cached != null) {
                local.update { it.copy(profilePhotoBytes = cached) }
            }
        }
        viewModelScope.launch {
            repository.ensureSeededAddresses(ownerUid = ownerUid)
            currentUser?.let { user ->
                repository.syncWithCloud(user)
                val syncedPhoto = repository.fetchAndCacheProfilePhoto(user.uid)
                if (syncedPhoto != null) {
                    local.update { it.copy(profilePhotoBytes = syncedPhoto) }
                }
            }
        }
        connectivityObserver?.let { observer ->
            viewModelScope.launch {
                observer.isOnline.collect { online ->
                        repository.updateOnlineStatus(online)
                        if (online && currentUser != null) {
                            repository.syncWithCloud(currentUser)
                        }
                    }
            }
        }
    }

    val uiState: StateFlow<SwiftUiState> = combine(
        local,
        repository.cartFlow,
        repository.ordersFlow,
        repository.addressesFlow,
        combine(repository.favoriteIdsFlow, cloudBundleFlow) { favs, cloud -> favs to cloud },
    ) { loc, cart, orders, addresses, (favs, cloud) ->
        SwiftUiState(
            activeTab = loc.activeTab,
            selectedVendorId = loc.selectedVendorId,
            selectedOrderId = loc.selectedOrderId,
            showAddressSheet = loc.showAddressSheet,
            showAccountSheet = loc.showAccountSheet,
            searchQuery = loc.searchQuery,
            selectedCategory = loc.selectedCategory,
            favoritesOnly = loc.favoritesOnly,
            ordersFilterActive = loc.ordersFilterActive,
            promoInput = loc.promoInput,
            tipCents = loc.tipCents,
            dropoffNote = loc.dropoffNote,
            cartItems = cart,
            orders = orders,
            addresses = addresses,
            favoriteVendorIds = favs,
            pendingCartSwitch = loc.pendingCartSwitch,
            snackbarMessage = loc.snackbarMessage,
            userProfile = cloud.profile,
            syncSnapshot = cloud.syncSnapshot,
            pendingSyncCount = cloud.pendingCount,
            profilePhotoBytes = loc.profilePhotoBytes,
            profilePhotoSaving = loc.profilePhotoSaving,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SwiftUiState(),
    )

    private fun triggerBackgroundSync() {
        val user = currentUser ?: return
        viewModelScope.launch {
            repository.syncWithCloud(user)
        }
    }

    fun syncNow() {
        val user = currentUser ?: return
        viewModelScope.launch {
            val result = repository.syncWithCloud(user)
            val syncedPhoto = repository.fetchAndCacheProfilePhoto(user.uid)
            if (syncedPhoto != null) {
                local.update { it.copy(profilePhotoBytes = syncedPhoto) }
            }
            result.onSuccess {
                showMessage("Cloud sync complete")
            }.onFailure { err ->
                showMessage(err.message ?: "Sync failed — will retry when online")
            }
        }
    }

    fun updateProfilePhoto(sourceUri: Uri) {
        val uid = ownerUid
        if (uid.isBlank()) {
            showMessage("Sign in to save a profile photo")
            return
        }
        local.update { it.copy(profilePhotoSaving = true) }
        viewModelScope.launch {
            val result = repository.saveProfilePhoto(uid, sourceUri)
            result.onSuccess { bytes ->
                local.update {
                    it.copy(
                        profilePhotoBytes = bytes,
                        profilePhotoSaving = false,
                        snackbarMessage = "Profile photo saved & synced free via Firestore",
                    )
                }
            }.onFailure { err ->
                val cached = repository.loadLocalProfilePhotoBytes(uid)
                local.update {
                    it.copy(
                        profilePhotoBytes = cached ?: it.profilePhotoBytes,
                        profilePhotoSaving = false,
                        snackbarMessage = err.message ?: "Saved locally; cloud sync will retry",
                    )
                }
            }
        }
    }

    fun removeProfilePhoto() {
        val uid = ownerUid
        if (uid.isBlank()) return
        local.update { it.copy(profilePhotoSaving = true) }
        viewModelScope.launch {
            repository.removeProfilePhoto(uid)
            local.update {
                it.copy(
                    profilePhotoBytes = null,
                    profilePhotoSaving = false,
                    snackbarMessage = "Profile photo removed",
                )
            }
        }
    }

    fun selectTab(tab: SwiftTab) {
        local.update { it.copy(activeTab = tab, selectedVendorId = null, selectedOrderId = null) }
    }

    fun openVendor(vendorId: String) {
        local.update { it.copy(selectedVendorId = vendorId, selectedOrderId = null) }
    }

    fun closeVendor() {
        local.update { it.copy(selectedVendorId = null) }
    }

    fun openOrder(orderId: Long) {
        local.update { it.copy(selectedOrderId = orderId, selectedVendorId = null, activeTab = SwiftTab.ORDERS) }
    }

    fun closeOrder() {
        local.update { it.copy(selectedOrderId = null) }
    }

    fun toggleAddressSheet(show: Boolean) {
        local.update { it.copy(showAddressSheet = show) }
    }

    fun toggleAccountSheet(show: Boolean) {
        local.update { it.copy(showAccountSheet = show) }
    }

    fun updateSearch(query: String) {
        local.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(category: DeliveryCategory) {
        local.update { it.copy(selectedCategory = category) }
    }

    fun toggleFavoritesOnly() {
        local.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    }

    fun setOrdersFilterActive(active: Boolean) {
        local.update { it.copy(ordersFilterActive = active) }
    }

    fun updatePromo(promo: String) {
        local.update { it.copy(promoInput = promo) }
    }

    fun selectTip(cents: Int) {
        local.update { it.copy(tipCents = cents) }
    }

    fun updateDropoffNote(note: String) {
        local.update { it.copy(dropoffNote = note) }
    }

    fun clearMessage() {
        local.update { it.copy(snackbarMessage = null) }
    }

    fun toggleFavorite(vendorId: String) {
        val isFav = uiState.value.favoriteVendorIds.contains(vendorId)
        viewModelScope.launch {
            repository.toggleFavorite(vendorId, isFav, ownerUid = ownerUid)
            triggerBackgroundSync()
        }
    }

    fun addToCart(vendor: Vendor, item: MenuItem, note: String = "") {
        viewModelScope.launch {
            val added = repository.addToCart(vendor, item, note, clearIfDifferentVendor = false)
            if (added) {
                showMessage("Added ${item.name} to bag")
            } else {
                local.update { it.copy(pendingCartSwitch = PendingCartSwitch(vendor, item, note)) }
            }
        }
    }

    fun confirmCartSwitch() {
        val pending = local.value.pendingCartSwitch ?: return
        local.update { it.copy(pendingCartSwitch = null) }
        viewModelScope.launch {
            repository.addToCart(pending.vendor, pending.item, pending.note, clearIfDifferentVendor = true)
            showMessage("Started new bag from ${pending.vendor.name}")
        }
    }

    fun dismissCartSwitch() {
        local.update { it.copy(pendingCartSwitch = null) }
    }

    fun changeCartQuantity(itemId: String, delta: Int) {
        viewModelScope.launch { repository.updateCartQuantity(itemId, delta) }
    }

    fun removeCartItem(itemId: String) {
        viewModelScope.launch { repository.removeCartItem(itemId) }
    }

    fun clearCart() {
        viewModelScope.launch {
            repository.clearCart()
            showMessage("Bag cleared")
        }
    }

    fun placeOrder() {
        val current = uiState.value
        val address = current.activeAddress
        if (address == null) {
            toggleAddressSheet(true)
            showMessage("Add a delivery address first")
            return
        }
        viewModelScope.launch {
            val order = repository.placeFoodOrder(
                address = address,
                dropoffInstructions = current.dropoffNote,
                promoRaw = current.promoInput,
                tipCents = current.tipCents,
                ownerUid = ownerUid,
            )
            if (order != null) {
                local.update {
                    it.copy(
                        promoInput = "",
                        dropoffNote = "",
                        activeTab = SwiftTab.ORDERS,
                        selectedOrderId = order.id,
                        ordersFilterActive = true,
                        snackbarMessage = "Order ${order.orderNumber} placed!",
                    )
                }
                triggerBackgroundSync()
                scheduleAutoProgress(order.id)
            }
        }
    }

    fun bookParcel(
        pickupAddress: String,
        dropoffAddress: String,
        recipientName: String,
        packageNote: String,
        size: ParcelSize,
        speed: ParcelSpeed,
    ) {
        if (pickupAddress.isBlank() || dropoffAddress.isBlank()) {
            showMessage("Enter both pickup and drop-off addresses")
            return
        }
        viewModelScope.launch {
            val order = repository.bookParcelCourier(
                pickupAddress = pickupAddress,
                dropoffAddress = dropoffAddress,
                recipientName = recipientName,
                packageNote = packageNote,
                size = size,
                speed = speed,
                ownerUid = ownerUid,
            )
            local.update {
                it.copy(
                    activeTab = SwiftTab.ORDERS,
                    selectedOrderId = order.id,
                    ordersFilterActive = true,
                    snackbarMessage = "Courier booked · ${order.orderNumber}",
                )
            }
            triggerBackgroundSync()
            scheduleAutoProgress(order.id)
        }
    }

    private fun scheduleAutoProgress(orderId: Long) {
        viewModelScope.launch {
            delay(8_000L)
            repository.advanceOrderStep(orderId)
            triggerBackgroundSync()
            delay(10_000L)
            repository.advanceOrderStep(orderId)
            triggerBackgroundSync()
        }
    }

    fun advanceOrder(orderId: Long) {
        viewModelScope.launch {
            repository.advanceOrderStep(orderId)
            triggerBackgroundSync()
        }
    }

    fun cancelOrder(orderId: Long) {
        viewModelScope.launch {
            repository.cancelOrder(orderId)
            showMessage("Order cancelled")
            triggerBackgroundSync()
        }
    }

    fun rateOrder(orderId: Long, rating: Int) {
        viewModelScope.launch {
            repository.rateOrder(orderId, rating)
            showMessage("Thanks for rating $rating stars!")
            triggerBackgroundSync()
        }
    }

    fun reorder(order: DeliveryOrderEntity) {
        viewModelScope.launch {
            val count = repository.reorderFrom(order)
            if (count > 0) {
                local.update {
                    it.copy(
                        activeTab = SwiftTab.CART,
                        selectedOrderId = null,
                        snackbarMessage = "Added $count items back to bag",
                    )
                }
            } else {
                showMessage("Could not reorder this item automatically")
            }
        }
    }

    fun addAddress(label: String, street: String, instructions: String) {
        if (street.isBlank()) {
            showMessage("Please enter a street address")
            return
        }
        viewModelScope.launch {
            repository.addAddress(label, street, instructions, makeDefault = true, ownerUid = ownerUid)
            toggleAddressSheet(false)
            showMessage("Saved delivery address")
            triggerBackgroundSync()
        }
    }

    fun setDefaultAddress(id: Long) {
        viewModelScope.launch {
            repository.setDefaultAddress(id)
            toggleAddressSheet(false)
            triggerBackgroundSync()
        }
    }

    fun deleteAddress(id: Long) {
        viewModelScope.launch {
            repository.deleteAddress(id)
            triggerBackgroundSync()
        }
    }

    private fun showMessage(msg: String) {
        local.update { it.copy(snackbarMessage = msg) }
    }

    class Factory(
        private val repository: SwiftDropRepository,
        private val currentUser: AuthUser? = null,
        private val connectivityObserver: ConnectivityObserver? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SwiftDropViewModel(repository, currentUser, connectivityObserver) as T
        }
    }
}
