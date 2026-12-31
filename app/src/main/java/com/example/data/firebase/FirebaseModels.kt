package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

object SyncStatus {
    const val SYNCED = "SYNCED"
    const val PENDING = "PENDING"
    const val SYNCING = "SYNCING"
    const val ERROR = "ERROR"
    const val OFFLINE = "OFFLINE"
}

enum class UserRole(val wireValue: String, val label: String) {
    CUSTOMER("CUSTOMER", "Customer"),
    RESTAURANT_OWNER("RESTAURANT_OWNER", "Restaurant Owner"),
    DELIVERY_RIDER("DELIVERY_RIDER", "Delivery Rider"),
    ADMINISTRATOR("ADMINISTRATOR", "Administrator");

    companion object {
        fun fromWire(value: String?): UserRole =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: CUSTOMER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String? = null,
    val displayName: String = "",
    val photoUrl: String? = null,
    val phone: String? = null,
    val role: String = UserRole.CUSTOMER.wireValue,
    val accountStatus: String = "ACTIVE",
    val lastSyncedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val parsedRole: UserRole get() = UserRole.fromWire(role)
    val suspended: Boolean get() = accountStatus.equals("SUSPENDED", ignoreCase = true)
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class OrderDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderNumber: String = "",
    val orderType: String = "FOOD",
    val vendorId: String? = null,
    val restaurantOwnerId: String? = null,
    val riderId: String? = null,
    val riderStage: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val itemsSummary: String = "",
    val status: String = "CONFIRMED",
    val statusStep: Int = 0,
    val pickupLabel: String = "",
    val pickupInstructions: String = "",
    val dropoffAddress: String = "",
    val dropoffInstructions: String = "",
    val courierName: String = "",
    val courierVehicle: String = "",
    val subtotalCents: Int = 0,
    val deliveryFeeCents: Int = 0,
    val serviceFeeCents: Int = 0,
    val discountCents: Int = 0,
    val tipCents: Int = 0,
    val totalCents: Int = 0,
    val etaMinutes: Int = 0,
    val userRating: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: 0L
    val updatedAtMillis: Long get() = updatedAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class AddressDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val street: String = "",
    val instructions: String = "",
    val defaultAddress: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: 0L
    val updatedAtMillis: Long get() = updatedAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class FavoriteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val vendorId: String = "",
    val createdAt: Timestamp? = null,
) {
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class NotificationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val read: Boolean = false,
    val orderId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

object FirestoreMappers {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun DocumentSnapshot.toUserProfileDoc(): UserProfileDoc = UserProfileDoc(
        id = id,
        uid = getString("uid").orEmpty(),
        email = getString("email"),
        displayName = getString("displayName").orEmpty(),
        photoUrl = getString("photoUrl"),
        phone = getString("phone"),
        role = getString("role") ?: UserRole.CUSTOMER.wireValue,
        accountStatus = getString("accountStatus") ?: "ACTIVE",
        lastSyncedAt = getTimestamp("lastSyncedAt", estimate),
        createdAt = getTimestamp("createdAt", estimate),
        updatedAt = getTimestamp("updatedAt", estimate),
    )

    fun DocumentSnapshot.toOrderDoc(): OrderDoc = OrderDoc(
        id = id,
        userId = getString("userId").orEmpty(),
        orderNumber = getString("orderNumber").orEmpty(),
        orderType = getString("orderType") ?: "FOOD",
        vendorId = getString("vendorId"),
        restaurantOwnerId = getString("restaurantOwnerId"),
        riderId = getString("riderId"),
        riderStage = getString("riderStage"),
        title = getString("title").orEmpty(),
        subtitle = getString("subtitle").orEmpty(),
        itemsSummary = getString("itemsSummary").orEmpty(),
        status = getString("status") ?: "CONFIRMED",
        statusStep = (get("statusStep") as? Number)?.toInt() ?: 0,
        pickupLabel = getString("pickupLabel").orEmpty(),
        pickupInstructions = getString("pickupInstructions").orEmpty(),
        dropoffAddress = getString("dropoffAddress").orEmpty(),
        dropoffInstructions = getString("dropoffInstructions").orEmpty(),
        courierName = getString("courierName").orEmpty(),
        courierVehicle = getString("courierVehicle").orEmpty(),
        subtotalCents = (get("subtotalCents") as? Number)?.toInt() ?: 0,
        deliveryFeeCents = (get("deliveryFeeCents") as? Number)?.toInt() ?: 0,
        serviceFeeCents = (get("serviceFeeCents") as? Number)?.toInt() ?: 0,
        discountCents = (get("discountCents") as? Number)?.toInt() ?: 0,
        tipCents = (get("tipCents") as? Number)?.toInt() ?: 0,
        totalCents = (get("totalCents") as? Number)?.toInt() ?: 0,
        etaMinutes = (get("etaMinutes") as? Number)?.toInt() ?: 0,
        userRating = (get("userRating") as? Number)?.toInt() ?: 0,
        createdAt = getTimestamp("createdAt", estimate),
        updatedAt = getTimestamp("updatedAt", estimate),
    )

    fun DocumentSnapshot.toAddressDoc(): AddressDoc = AddressDoc(
        id = id,
        userId = getString("userId").orEmpty(),
        label = getString("label").orEmpty(),
        street = getString("street").orEmpty(),
        instructions = getString("instructions").orEmpty(),
        defaultAddress = getBoolean("defaultAddress") ?: false,
        createdAt = getTimestamp("createdAt", estimate),
        updatedAt = getTimestamp("updatedAt", estimate),
    )

    fun DocumentSnapshot.toFavoriteDoc(): FavoriteDoc = FavoriteDoc(
        id = id,
        userId = getString("userId").orEmpty(),
        vendorId = getString("vendorId").orEmpty(),
        createdAt = getTimestamp("createdAt", estimate),
    )

    fun userCreateMap(
        uid: String,
        displayName: String,
        email: String?,
        photoUrl: String?,
    ): Map<String, Any> = mapOf(
        "uid" to uid,
        "displayName" to displayName.trim().ifBlank { "SwiftDrop User" }.take(100),
        "email" to email?.trim()?.take(160),
        "photoUrl" to photoUrl?.trim()?.take(500),
        "role" to UserRole.CUSTOMER.wireValue,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }

    fun userUpdateMap(
        displayName: String,
        photoUrl: String?,
        phone: String?,
        markSynced: Boolean = true,
    ): Map<String, Any> = buildMap {
        put("displayName", displayName.trim().ifBlank { "SwiftDrop User" }.take(100))
        if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.trim().take(500))
        if (!phone.isNullOrBlank()) put("phone", phone.trim().take(30))
        if (markSynced) put("lastSyncedAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}
