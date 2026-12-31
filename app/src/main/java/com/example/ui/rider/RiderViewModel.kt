package com.example.ui.rider

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwiftDropRepository
import com.example.data.firebase.AuthUser
import com.example.data.firebase.ConnectivityObserver
import com.example.data.firebase.DeliveryRiderRepository
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.RiderProfileDoc
import com.example.data.firebase.RiderStage
import com.example.data.firebase.RiderTransition
import com.example.data.firebase.RiderValidators
import com.example.data.firebase.UserProfileDoc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RiderTab(val label: String) {
    OVERVIEW("Overview"),
    ACTIVE("Active"),
    HISTORY("History"),
    PROFILE("Profile"),
}

data class RiderUiState(
    val activeTab: RiderTab = RiderTab.OVERVIEW,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isOnline: Boolean = true,
    val riderProfile: RiderProfileDoc? = null,
    val assignedOrders: List<OrderDoc> = emptyList(),
    val userProfile: UserProfileDoc? = null,
    val showAccountSheet: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
) {
    val isAvailable: Boolean get() = riderProfile?.available ?: false

    val activeDeliveries: List<OrderDoc>
        get() = assignedOrders.filter { !RiderValidators.isTerminalOrderStatus(it.status) }

    val availableAssignedDeliveries: List<OrderDoc>
        get() = activeDeliveries.filter { RiderValidators.resolveCurrentStage(it) == RiderStage.ASSIGNED }

    val inProgressDeliveries: List<OrderDoc>
        get() = activeDeliveries.filter { RiderValidators.resolveCurrentStage(it) != RiderStage.ASSIGNED }

    val completedDeliveries: List<OrderDoc>
        get() = assignedOrders.filter { it.status == "DELIVERED" }

    val historyDeliveries: List<OrderDoc>
        get() = assignedOrders.filter { RiderValidators.isTerminalOrderStatus(it.status) }

    val totalEarningsCents: Int
        get() = completedDeliveries.sumOf { it.deliveryFeeCents + it.tipCents }
}

private data class RiderLocalState(
    val activeTab: RiderTab = RiderTab.OVERVIEW,
    val isSaving: Boolean = false,
    val showAccountSheet: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
)

class RiderViewModel(
    private val riderRepository: DeliveryRiderRepository,
    private val swiftDropRepository: SwiftDropRepository,
    private val connectivityObserver: ConnectivityObserver,
    val currentUser: AuthUser,
) : ViewModel() {

    private val local = MutableStateFlow(RiderLocalState())

    private val riderProfileFlow = riderRepository.observeRiderProfile(currentUser.uid).map { res ->
        res.onFailure { err ->
            local.update { it.copy(snackbarMessage = "Profile load error: ${err.message}") }
        }
        res.getOrNull()
    }

    private val ordersFlow = riderRepository.observeAssignedOrders(currentUser.uid).map { res ->
        res.onFailure { err ->
            local.update { it.copy(errorMessage = err.message ?: "Unable to load assigned deliveries.") }
        }
        if (res.isSuccess) {
            local.update { it.copy(errorMessage = null) }
        }
        res.getOrDefault(emptyList()) to true
    }

    private val userProfileFlow = swiftDropRepository.observeUserProfile(currentUser.uid).map { it.getOrNull() }

    val uiState: StateFlow<RiderUiState> = combine(
        local,
        riderProfileFlow,
        ordersFlow,
        userProfileFlow,
        connectivityObserver.isOnline,
    ) { loc, riderProfile, (orders, loaded), userProfile, online ->
        RiderUiState(
            activeTab = loc.activeTab,
            isLoading = !loaded,
            isSaving = loc.isSaving,
            isOnline = online,
            riderProfile = riderProfile,
            assignedOrders = orders,
            userProfile = userProfile,
            showAccountSheet = loc.showAccountSheet,
            snackbarMessage = loc.snackbarMessage,
            errorMessage = loc.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RiderUiState(),
    )

    fun selectTab(tab: RiderTab) = local.update { it.copy(activeTab = tab) }
    fun toggleAccountSheet(show: Boolean) = local.update { it.copy(showAccountSheet = show) }
    fun clearMessage() = local.update { it.copy(snackbarMessage = null) }

    fun setAvailability(available: Boolean) {
        val existing = uiState.value.riderProfile
        saveProfile(
            available = available,
            vehicleLabel = existing?.vehicleLabel.orEmpty(),
            phone = existing?.phone.orEmpty(),
            successText = if (available) "You are now online for deliveries" else "You are now offline",
        )
    }

    fun saveProfile(
        available: Boolean,
        vehicleLabel: String,
        phone: String,
        successText: String = "Rider profile saved",
    ) {
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = riderRepository.saveRiderProfile(
                available = available,
                vehicleLabel = vehicleLabel,
                phone = phone,
            )
            local.update {
                it.copy(
                    isSaving = false,
                    snackbarMessage = res.fold(
                        onSuccess = { successText },
                        onFailure = { err -> err.message ?: "Could not save rider profile" },
                    ),
                )
            }
        }
    }

    fun advanceOrder(order: OrderDoc, transition: RiderTransition, etaMinutes: Int = transition.defaultEtaMinutes) {
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = riderRepository.advanceOrderStage(order, transition, etaMinutes)
            local.update {
                it.copy(
                    isSaving = false,
                    snackbarMessage = res.fold(
                        onSuccess = { "Order ${order.orderNumber} updated to ${transition.stage.label}" },
                        onFailure = { err -> err.message ?: "Delivery update failed" },
                    ),
                )
            }
        }
    }

    fun updateEta(order: OrderDoc, etaRaw: String) {
        val parsedEta = RiderValidators.parseEtaMinutes(etaRaw)
        if (parsedEta == null) {
            local.update {
                it.copy(
                    snackbarMessage = "Enter a valid ETA between ${RiderValidators.MIN_ETA_MINUTES} and ${RiderValidators.MAX_ETA_MINUTES} minutes.",
                )
            }
            return
        }
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = riderRepository.updateOrderEta(order, parsedEta)
            local.update {
                it.copy(
                    isSaving = false,
                    snackbarMessage = res.fold(
                        onSuccess = { "Updated ETA for ${order.orderNumber} to $parsedEta min" },
                        onFailure = { err -> err.message ?: "ETA update failed" },
                    ),
                )
            }
        }
    }

    class Factory(
        private val riderRepository: DeliveryRiderRepository,
        private val swiftDropRepository: SwiftDropRepository,
        private val connectivityObserver: ConnectivityObserver,
        private val currentUser: AuthUser,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RiderViewModel(
                riderRepository = riderRepository,
                swiftDropRepository = swiftDropRepository,
                connectivityObserver = connectivityObserver,
                currentUser = currentUser,
            ) as T
        }
    }
}
