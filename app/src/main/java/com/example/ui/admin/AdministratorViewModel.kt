package com.example.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SwiftDropRepository
import com.example.data.firebase.AdminAuditLogDoc
import com.example.data.firebase.AdminOverviewMetrics
import com.example.data.firebase.AdminValidators
import com.example.data.firebase.AdministratorRepository
import com.example.data.firebase.AuthUser
import com.example.data.firebase.ConnectivityObserver
import com.example.data.firebase.MenuItemDoc
import com.example.data.firebase.OrderDateFilter
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.RestaurantApplicationDoc
import com.example.data.firebase.RestaurantDoc
import com.example.data.firebase.RiderApplicationDoc
import com.example.data.firebase.RiderProfileDoc
import com.example.data.firebase.UserProfileDoc
import com.example.data.firebase.UserRole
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

enum class AdminTab(val label: String) {
    OVERVIEW("Overview"),
    USERS("Users"),
    STORES("Stores"),
    RIDERS("Riders"),
    ORDERS("Orders"),
}

data class AdminUiState(
    val activeTab: AdminTab = AdminTab.OVERVIEW,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isOnline: Boolean = true,
    val users: List<UserProfileDoc> = emptyList(),
    val restaurants: List<RestaurantDoc> = emptyList(),
    val restaurantApplications: List<RestaurantApplicationDoc> = emptyList(),
    val riderApplications: List<RiderApplicationDoc> = emptyList(),
    val riderProfiles: Map<String, RiderProfileDoc> = emptyMap(),
    val orders: List<OrderDoc> = emptyList(),
    val auditLogs: List<AdminAuditLogDoc> = emptyList(),
    val inspectedRestaurantId: String? = null,
    val inspectedMenuItems: List<MenuItemDoc> = emptyList(),
    val userSearchQuery: String = "",
    val userRoleFilter: UserRole? = null,
    val orderSearchQuery: String = "",
    val orderStatusFilter: String? = null,
    val orderRestaurantFilterId: String? = null,
    val orderRiderFilterId: String? = null,
    val orderDateFilter: OrderDateFilter = OrderDateFilter.ALL,
    val currentUserProfile: UserProfileDoc? = null,
    val showAccountSheet: Boolean = false,
    val showAuditSheet: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
) {
    val metrics: AdminOverviewMetrics
        get() = AdminValidators.computeMetrics(
            users = users,
            restaurants = restaurants,
            restaurantApps = restaurantApplications,
            riderApps = riderApplications,
            orders = orders,
        )

    val filteredUsers: List<UserProfileDoc>
        get() = AdminValidators.filterUsers(users, userSearchQuery, userRoleFilter)

    val registeredRiders: List<UserProfileDoc>
        get() = users.filter { it.parsedRole == UserRole.DELIVERY_RIDER }

    val activeAssignableRiders: List<UserProfileDoc>
        get() = registeredRiders.filter { !it.suspended }

    val filteredOrders: List<OrderDoc>
        get() = AdminValidators.filterOrders(
            orders = orders,
            query = orderSearchQuery,
            statusFilter = orderStatusFilter,
            restaurantFilterId = orderRestaurantFilterId,
            riderFilterId = orderRiderFilterId,
            dateFilter = orderDateFilter,
            nowMillis = System.currentTimeMillis(),
        )

    fun userById(uid: String?): UserProfileDoc? =
        if (uid.isNullOrBlank()) null else users.firstOrNull { it.uid == uid }

    fun restaurantById(id: String?): RestaurantDoc? =
        if (id.isNullOrBlank()) null else restaurants.firstOrNull { it.id == id }

    fun ordersForRider(uid: String): List<OrderDoc> =
        orders.filter { it.riderId == uid }
}

private data class AdminLocalState(
    val activeTab: AdminTab = AdminTab.OVERVIEW,
    val isSaving: Boolean = false,
    val inspectedRestaurantId: String? = null,
    val userSearchQuery: String = "",
    val userRoleFilter: UserRole? = null,
    val orderSearchQuery: String = "",
    val orderStatusFilter: String? = null,
    val orderRestaurantFilterId: String? = null,
    val orderRiderFilterId: String? = null,
    val orderDateFilter: OrderDateFilter = OrderDateFilter.ALL,
    val showAccountSheet: Boolean = false,
    val showAuditSheet: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
)

private data class AdminCoreCollections(
    val users: List<UserProfileDoc>,
    val usersLoaded: Boolean,
    val restaurants: List<RestaurantDoc>,
    val orders: List<OrderDoc>,
    val riderProfiles: Map<String, RiderProfileDoc>,
)

private data class AdminOpsCollections(
    val restaurantApps: List<RestaurantApplicationDoc>,
    val riderApps: List<RiderApplicationDoc>,
    val auditLogs: List<AdminAuditLogDoc>,
    val inspectedMenuItems: List<MenuItemDoc>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class AdministratorViewModel(
    private val adminRepository: AdministratorRepository,
    private val swiftDropRepository: SwiftDropRepository,
    private val connectivityObserver: ConnectivityObserver,
    val currentUser: AuthUser,
) : ViewModel() {

    private val local = MutableStateFlow(AdminLocalState())

    private val usersFlow = adminRepository.observeAllUsers().map { res ->
        res.onFailure { err ->
            local.update { it.copy(errorMessage = err.message ?: "Admin access required to list users.") }
        }
        if (res.isSuccess) local.update { it.copy(errorMessage = null) }
        res.getOrDefault(emptyList()) to true
    }

    private val restaurantsFlow = adminRepository.observeAllRestaurants().map { res ->
        res.getOrDefault(emptyList())
    }

    private val ordersFlow = adminRepository.observeAllOrders().map { res ->
        res.getOrDefault(emptyList())
    }

    private val riderProfilesFlow = adminRepository.observeAllRiderProfiles().map { res ->
        res.getOrDefault(emptyList()).associateBy { it.userId.ifBlank { it.id } }
    }

    private val restaurantAppsFlow = adminRepository.observeRestaurantApplications().map { res ->
        res.getOrDefault(emptyList())
    }

    private val riderAppsFlow = adminRepository.observeRiderApplications().map { res ->
        res.getOrDefault(emptyList())
    }

    private val auditLogsFlow = adminRepository.observeAuditLogs().map { res ->
        res.getOrDefault(emptyList())
    }

    private val inspectedMenuFlow = local
        .map { it.inspectedRestaurantId }
        .flatMapLatest { restId ->
            if (restId.isNullOrBlank()) flowOf(emptyList())
            else adminRepository.observeMenuItemsForRestaurant(restId).map { it.getOrDefault(emptyList()) }
        }

    private val currentProfileFlow = swiftDropRepository.observeUserProfile(currentUser.uid).map { it.getOrNull() }

    private val coreFlow = combine(
        usersFlow,
        restaurantsFlow,
        ordersFlow,
        riderProfilesFlow,
    ) { (users, loaded), restaurants, orders, riderProfiles ->
        AdminCoreCollections(
            users = users,
            usersLoaded = loaded,
            restaurants = restaurants,
            orders = orders,
            riderProfiles = riderProfiles,
        )
    }

    private val opsFlow = combine(
        restaurantAppsFlow,
        riderAppsFlow,
        auditLogsFlow,
        inspectedMenuFlow,
    ) { restApps, riderApps, logs, menu ->
        AdminOpsCollections(
            restaurantApps = restApps,
            riderApps = riderApps,
            auditLogs = logs,
            inspectedMenuItems = menu,
        )
    }

    val uiState: StateFlow<AdminUiState> = combine(
        local,
        coreFlow,
        opsFlow,
        currentProfileFlow,
        connectivityObserver.isOnline,
    ) { loc, core, ops, myProfile, online ->
        AdminUiState(
            activeTab = loc.activeTab,
            isLoading = !core.usersLoaded,
            isSaving = loc.isSaving,
            isOnline = online,
            users = core.users,
            restaurants = core.restaurants,
            restaurantApplications = ops.restaurantApps,
            riderApplications = ops.riderApps,
            riderProfiles = core.riderProfiles,
            orders = core.orders,
            auditLogs = ops.auditLogs,
            inspectedRestaurantId = loc.inspectedRestaurantId,
            inspectedMenuItems = ops.inspectedMenuItems,
            userSearchQuery = loc.userSearchQuery,
            userRoleFilter = loc.userRoleFilter,
            orderSearchQuery = loc.orderSearchQuery,
            orderStatusFilter = loc.orderStatusFilter,
            orderRestaurantFilterId = loc.orderRestaurantFilterId,
            orderRiderFilterId = loc.orderRiderFilterId,
            orderDateFilter = loc.orderDateFilter,
            currentUserProfile = myProfile,
            showAccountSheet = loc.showAccountSheet,
            showAuditSheet = loc.showAuditSheet,
            snackbarMessage = loc.snackbarMessage,
            errorMessage = loc.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AdminUiState(),
    )

    fun selectTab(tab: AdminTab) = local.update { it.copy(activeTab = tab) }
    fun setUserSearch(query: String) = local.update { it.copy(userSearchQuery = query) }
    fun setUserRoleFilter(role: UserRole?) = local.update { it.copy(userRoleFilter = role) }
    fun setOrderSearch(query: String) = local.update { it.copy(orderSearchQuery = query) }
    fun setOrderStatusFilter(status: String?) = local.update { it.copy(orderStatusFilter = status) }
    fun setOrderRestaurantFilter(restId: String?) = local.update { it.copy(orderRestaurantFilterId = restId) }
    fun setOrderRiderFilter(riderId: String?) = local.update { it.copy(orderRiderFilterId = riderId) }
    fun setOrderDateFilter(filter: OrderDateFilter) = local.update { it.copy(orderDateFilter = filter) }
    fun inspectRestaurantMenu(restaurantId: String?) = local.update { it.copy(inspectedRestaurantId = restaurantId) }
    fun toggleAccountSheet(show: Boolean) = local.update { it.copy(showAccountSheet = show) }
    fun toggleAuditSheet(show: Boolean) = local.update { it.copy(showAuditSheet = show) }
    fun clearMessage() = local.update { it.copy(snackbarMessage = null) }

    fun clearOrderFilters() = local.update {
        it.copy(
            orderSearchQuery = "",
            orderStatusFilter = null,
            orderRestaurantFilterId = null,
            orderRiderFilterId = null,
            orderDateFilter = OrderDateFilter.ALL,
        )
    }

    fun setUserSuspended(target: UserProfileDoc, suspend: Boolean, reason: String = "") {
        runAction(
            successMsg = if (suspend) "${target.displayName} suspended" else "${target.displayName} reactivated",
        ) {
            adminRepository.setUserSuspended(target, suspend, reason)
        }
    }

    fun setRestaurantSuspended(restaurant: RestaurantDoc, suspend: Boolean, reason: String = "") {
        runAction(
            successMsg = if (suspend) "${restaurant.name} suspended" else "${restaurant.name} reactivated",
        ) {
            adminRepository.setRestaurantSuspended(restaurant, suspend, reason)
        }
    }

    fun reviewRestaurantApplication(app: RestaurantApplicationDoc, approve: Boolean, note: String) {
        runAction(
            successMsg = "${app.restaurantName} ${if (approve) "approved" else "rejected"}",
        ) {
            adminRepository.reviewRestaurantApplication(app, approve, note)
        }
    }

    fun reviewRiderApplication(app: RiderApplicationDoc, approve: Boolean, note: String) {
        runAction(
            successMsg = "${app.fullName} ${if (approve) "approved as Delivery Rider" else "rejected"}",
        ) {
            adminRepository.reviewRiderApplication(app, approve, note)
        }
    }

    fun assignRiderToOrder(order: OrderDoc, rider: UserProfileDoc) {
        runAction(
            successMsg = "Assigned ${rider.displayName.ifBlank { rider.uid }} to ${order.orderNumber}",
        ) {
            adminRepository.assignRiderToOrder(order, rider)
        }
    }

    private fun runAction(successMsg: String, block: suspend () -> Result<Unit>) {
        local.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = block()
            local.update {
                it.copy(
                    isSaving = false,
                    snackbarMessage = res.fold(
                        onSuccess = { successMsg },
                        onFailure = { err -> err.message ?: "Operation failed" },
                    ),
                )
            }
        }
    }

    class Factory(
        private val adminRepository: AdministratorRepository,
        private val swiftDropRepository: SwiftDropRepository,
        private val connectivityObserver: ConnectivityObserver,
        private val currentUser: AuthUser,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdministratorViewModel(
                adminRepository = adminRepository,
                swiftDropRepository = swiftDropRepository,
                connectivityObserver = connectivityObserver,
                currentUser = currentUser,
            ) as T
        }
    }
}
