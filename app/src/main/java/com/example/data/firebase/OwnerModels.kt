package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class RestaurantDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val category: String = "",
    val tagline: String = "",
    val imageUrl: String? = null,
    val rating: Double = 0.0,
    val etaMinutes: Int = 25,
    val deliveryFeeCents: Int = 0,
    val open: Boolean = true,
    val suspended: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MenuItemDoc(
    @DocumentId val id: String = "",
    val restaurantId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val description: String = "",
    val priceCents: Int = 0,
    val imageUrl: String? = null,
    val available: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MenuItemMediaDoc(
    @DocumentId val id: String = "",
    val menuItemId: String = "",
    val restaurantId: String = "",
    val ownerId: String = "",
    val contentType: String = "image/jpeg",
    val sizeBytes: Int = 0,
    val dataUri: String = "",
    val updatedAt: Timestamp? = null,
)

data class OwnerOrderTransition(
    val status: String,
    val statusStep: Int,
    val etaMinutes: Int,
    val label: String,
)

/**
 * Pure Kotlin validation & authorization helpers for Restaurant Owner workflows.
 */
object OwnerValidators {
    fun canOwnerManageRestaurant(authenticatedUid: String?, restaurantOwnerId: String?): Boolean =
        !authenticatedUid.isNullOrBlank() && authenticatedUid == restaurantOwnerId

    fun canOwnerManageOrder(authenticatedUid: String?, orderRestaurantOwnerId: String?): Boolean =
        !authenticatedUid.isNullOrBlank() && authenticatedUid == orderRestaurantOwnerId

    fun parsePriceCents(rawInput: String): Int? {
        val cleaned = rawInput.trim()
            .replace(Regex("(?i)(ETB|Birr|Br|\\$)"), "")
            .replace(",", "")
            .trim()
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value < 0.0 || value > 5000.0) return null
        return kotlin.math.round(value * 100.0).toInt()
    }

    fun allowedNextTransitions(currentStatus: String, currentEtaMinutes: Int): List<OwnerOrderTransition> =
        when (currentStatus) {
            "CONFIRMED" -> listOf(
                OwnerOrderTransition("PREPARING", 1, currentEtaMinutes.coerceIn(5, 180), "Start preparing"),
                OwnerOrderTransition("CANCELLED", 0, 0, "Cancel order"),
            )
            "PREPARING" -> listOf(
                OwnerOrderTransition("PICKED_UP", 2, (currentEtaMinutes / 2).coerceAtLeast(5), "Ready / Out for delivery"),
                OwnerOrderTransition("CANCELLED", 0, 0, "Cancel order"),
            )
            "PICKED_UP" -> listOf(
                OwnerOrderTransition("DELIVERED", 3, 0, "Mark delivered"),
            )
            else -> emptyList()
        }

    fun resolveRoleDestination(role: UserRole?): RoleDestination = when (role ?: UserRole.CUSTOMER) {
        UserRole.CUSTOMER -> RoleDestination.CUSTOMER
        UserRole.RESTAURANT_OWNER -> RoleDestination.RESTAURANT_OWNER
        UserRole.DELIVERY_RIDER -> RoleDestination.DELIVERY_RIDER
        UserRole.ADMINISTRATOR -> RoleDestination.ADMINISTRATOR
    }
}

enum class RoleDestination {
    CUSTOMER,
    RESTAURANT_OWNER,
    DELIVERY_RIDER,
    ADMINISTRATOR,
}

object OwnerMappers {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun DocumentSnapshot.toRestaurantDoc(): RestaurantDoc = RestaurantDoc(
        id = id,
        ownerId = getString("ownerId").orEmpty(),
        name = getString("name").orEmpty(),
        category = getString("category").orEmpty(),
        tagline = getString("tagline").orEmpty(),
        imageUrl = getString("imageUrl"),
        rating = (get("rating") as? Number)?.toDouble() ?: 0.0,
        etaMinutes = (get("etaMinutes") as? Number)?.toInt() ?: 25,
        deliveryFeeCents = (get("deliveryFeeCents") as? Number)?.toInt() ?: 0,
        open = getBoolean("open") ?: true,
        suspended = getBoolean("suspended") ?: false,
        createdAt = getTimestamp("createdAt", estimate),
        updatedAt = getTimestamp("updatedAt", estimate),
    )

    fun DocumentSnapshot.toMenuItemDoc(): MenuItemDoc = MenuItemDoc(
        id = id,
        restaurantId = getString("restaurantId").orEmpty(),
        ownerId = getString("ownerId").orEmpty(),
        name = getString("name").orEmpty(),
        description = getString("description").orEmpty(),
        priceCents = (get("priceCents") as? Number)?.toInt() ?: 0,
        imageUrl = getString("imageUrl"),
        available = getBoolean("available") ?: true,
        createdAt = getTimestamp("createdAt", estimate),
        updatedAt = getTimestamp("updatedAt", estimate),
    )

    fun DocumentSnapshot.toMenuItemMediaDoc(): MenuItemMediaDoc = MenuItemMediaDoc(
        id = id,
        menuItemId = getString("menuItemId").orEmpty(),
        restaurantId = getString("restaurantId").orEmpty(),
        ownerId = getString("ownerId").orEmpty(),
        contentType = getString("contentType") ?: "image/jpeg",
        sizeBytes = (get("sizeBytes") as? Number)?.toInt() ?: 0,
        dataUri = getString("dataUri").orEmpty(),
        updatedAt = getTimestamp("updatedAt", estimate),
    )
}
