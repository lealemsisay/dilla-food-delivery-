package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties

object AccountStatus {
    const val ACTIVE = "ACTIVE"
    const val SUSPENDED = "SUSPENDED"
}

enum class ApplicationStatus(val wireValue: String, val label: String) {
    PENDING("PENDING", "Pending"),
    APPROVED("APPROVED", "Approved"),
    REJECTED("REJECTED", "Rejected");

    companion object {
        fun fromWire(value: String?): ApplicationStatus =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: PENDING
    }
}

enum class OrderDateFilter(val label: String, val daysBack: Long?) {
    ALL("All dates", null),
    TODAY("Today", 1L),
    LAST_7_DAYS("7 days", 7L),
    LAST_30_DAYS("30 days", 30L),
}

@Keep
@IgnoreExtraProperties
data class RestaurantApplicationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val restaurantName: String = "",
    val category: String = "",
    val tagline: String = "",
    val phone: String = "",
    val address: String = "",
    val etaMinutes: Int = 25,
    val deliveryFeeCents: Int = 0,
    val status: String = ApplicationStatus.PENDING.wireValue,
    val reviewedBy: String? = null,
    val reviewedAt: Timestamp? = null,
    val reviewNote: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val parsedStatus: ApplicationStatus get() = ApplicationStatus.fromWire(status)
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class RiderApplicationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val vehicleLabel: String = "",
    val phone: String = "",
    val city: String = "",
    val licenseNote: String = "",
    val status: String = ApplicationStatus.PENDING.wireValue,
    val reviewedBy: String? = null,
    val reviewedAt: Timestamp? = null,
    val reviewNote: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val parsedStatus: ApplicationStatus get() = ApplicationStatus.fromWire(status)
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class AdminAuditLogDoc(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    val metadataNote: String = "",
    val createdAt: Timestamp? = null,
) {
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: 0L
}

data class AdminOverviewMetrics(
    val totalCustomers: Int = 0,
    val totalRestaurantOwners: Int = 0,
    val totalDeliveryRiders: Int = 0,
    val totalRestaurants: Int = 0,
    val pendingRestaurantApps: Int = 0,
    val pendingRiderApps: Int = 0,
    val activeOrders: Int = 0,
    val completedOrders: Int = 0,
    val cancelledOrders: Int = 0,
)

/**
 * Pure Kotlin authorization, filtering, and metrics helpers for Administrator workflows.
 * Mirrors firestore.rules protections (no self-modification, no modifying ADMINISTRATOR accounts).
 */
object AdminValidators {
    const val TRUSTED_ADMIN_EMAIL = "lealemsisay6@gmail.com"

    fun canModifyUserAccount(actorUid: String?, target: UserProfileDoc): Boolean =
        !actorUid.isNullOrBlank() &&
            target.uid.isNotBlank() &&
            actorUid != target.uid &&
            target.parsedRole != UserRole.ADMINISTRATOR

    fun resolveEffectiveDestination(
        profileRole: UserRole?,
        hasTrustedAdminAccess: Boolean,
    ): RoleDestination = if (hasTrustedAdminAccess || profileRole == UserRole.ADMINISTRATOR) {
        RoleDestination.ADMINISTRATOR
    } else {
        OwnerValidators.resolveRoleDestination(profileRole)
    }

    fun isVerifiedTrustedAdminEmail(email: String?, emailVerified: Boolean): Boolean =
        emailVerified && !email.isNullOrBlank() && email.trim().equals(TRUSTED_ADMIN_EMAIL, ignoreCase = true)

    fun computeMetrics(
        users: List<UserProfileDoc>,
        restaurants: List<RestaurantDoc>,
        restaurantApps: List<RestaurantApplicationDoc>,
        riderApps: List<RiderApplicationDoc>,
        orders: List<OrderDoc>,
    ): AdminOverviewMetrics = AdminOverviewMetrics(
        totalCustomers = users.count { it.parsedRole == UserRole.CUSTOMER },
        totalRestaurantOwners = users.count { it.parsedRole == UserRole.RESTAURANT_OWNER },
        totalDeliveryRiders = users.count { it.parsedRole == UserRole.DELIVERY_RIDER },
        totalRestaurants = restaurants.size,
        pendingRestaurantApps = restaurantApps.count { it.parsedStatus == ApplicationStatus.PENDING },
        pendingRiderApps = riderApps.count { it.parsedStatus == ApplicationStatus.PENDING },
        activeOrders = orders.count { it.status != "DELIVERED" && it.status != "CANCELLED" },
        completedOrders = orders.count { it.status == "DELIVERED" },
        cancelledOrders = orders.count { it.status == "CANCELLED" },
    )

    fun filterUsers(
        users: List<UserProfileDoc>,
        query: String,
        roleFilter: UserRole?,
    ): List<UserProfileDoc> {
        val needle = query.trim().lowercase()
        return users.filter { user ->
            val roleMatches = roleFilter == null || user.parsedRole == roleFilter
            val queryMatches = needle.isEmpty() ||
                user.displayName.lowercase().contains(needle) ||
                user.email.orEmpty().lowercase().contains(needle) ||
                user.uid.lowercase().contains(needle) ||
                user.phone.orEmpty().lowercase().contains(needle)
            roleMatches && queryMatches
        }
    }

    fun filterOrders(
        orders: List<OrderDoc>,
        query: String,
        statusFilter: String?,
        restaurantFilterId: String?,
        riderFilterId: String?,
        dateFilter: OrderDateFilter,
        nowMillis: Long,
    ): List<OrderDoc> {
        val needle = query.trim().lowercase()
        val cutoffMillis = dateFilter.daysBack?.let { days -> nowMillis - (days * 86_400_000L) }
        return orders.filter { order ->
            val statusOk = statusFilter.isNullOrBlank() || order.status == statusFilter
            val restaurantOk = restaurantFilterId.isNullOrBlank() || order.vendorId == restaurantFilterId
            val riderOk = when (riderFilterId) {
                null, "" -> true
                UNASSIGNED_RIDER_FILTER -> order.riderId.isNullOrBlank()
                else -> order.riderId == riderFilterId
            }
            val dateOk = cutoffMillis == null || order.createdAtMillis == 0L || order.createdAtMillis >= cutoffMillis
            val queryOk = needle.isEmpty() ||
                order.orderNumber.lowercase().contains(needle) ||
                order.title.lowercase().contains(needle) ||
                order.itemsSummary.lowercase().contains(needle) ||
                order.dropoffAddress.lowercase().contains(needle) ||
                order.userId.lowercase().contains(needle)
            statusOk && restaurantOk && riderOk && dateOk && queryOk
        }
    }

    fun canAssignRider(order: OrderDoc, rider: UserProfileDoc): Boolean =
        order.status != "DELIVERED" &&
            order.status != "CANCELLED" &&
            rider.parsedRole == UserRole.DELIVERY_RIDER &&
            !rider.suspended

    const val UNASSIGNED_RIDER_FILTER = "__UNASSIGNED__"
}

object AdminMappers {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun DocumentSnapshot.toRestaurantApplicationDoc(): RestaurantApplicationDoc = RestaurantApplicationDoc(
        id = id,
        userId = getString("userId").orEmpty(),
        restaurantName = getString("restaurantName").orEmpty(),
        category = getString("category").orEmpty(),
        tagline = getString("tagline").orEmpty(),
        phone = getString("phone").orEmpty(),
        address = getString("address").orEmpty(),
        etaMinutes = (get("etaMinutes") as? Number)?.toInt() ?: 25,
        deliveryFeeCents = (get("deliveryFeeCents") as? Number)?.toInt() ?: 0,
        status = getString("status") ?: ApplicationStatus.PENDING.wireValue,
        reviewedBy = getString("reviewedBy"),
        reviewedAt = getTimestamp("reviewedAt", estimate),
        reviewNote = getString("reviewNote").orEmpty(),
        createdAt = getTimestamp("createdAt", estimate),
        updatedAt = getTimestamp("updatedAt", estimate),
    )

    fun DocumentSnapshot.toRiderApplicationDoc(): RiderApplicationDoc = RiderApplicationDoc(
        id = id,
        userId = getString("userId").orEmpty(),
        fullName = getString("fullName").orEmpty(),
        vehicleLabel = getString("vehicleLabel").orEmpty(),
        phone = getString("phone").orEmpty(),
        city = getString("city").orEmpty(),
        licenseNote = getString("licenseNote").orEmpty(),
        status = getString("status") ?: ApplicationStatus.PENDING.wireValue,
        reviewedBy = getString("reviewedBy"),
        reviewedAt = getTimestamp("reviewedAt", estimate),
        reviewNote = getString("reviewNote").orEmpty(),
        createdAt = getTimestamp("createdAt", estimate),
        updatedAt = getTimestamp("updatedAt", estimate),
    )

    fun DocumentSnapshot.toAdminAuditLogDoc(): AdminAuditLogDoc = AdminAuditLogDoc(
        id = id,
        actorUid = getString("actorUid").orEmpty(),
        action = getString("action").orEmpty(),
        targetType = getString("targetType").orEmpty(),
        targetId = getString("targetId").orEmpty(),
        summary = getString("summary").orEmpty(),
        metadataNote = getString("metadataNote").orEmpty(),
        createdAt = getTimestamp("createdAt", estimate),
    )
}
