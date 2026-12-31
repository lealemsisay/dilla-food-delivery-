package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.firebase.SyncStatus

object OrderStatus {
    const val CONFIRMED = "CONFIRMED"
    const val PREPARING = "PREPARING"
    const val PICKED_UP = "PICKED_UP"
    const val DELIVERED = "DELIVERED"
    const val CANCELLED = "CANCELLED"
}

object OrderType {
    const val FOOD = "FOOD"
    const val PARCEL = "PARCEL"
}

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey val itemId: String,
    val vendorId: String,
    val vendorName: String,
    val name: String,
    val unitPriceCents: Int,
    val quantity: Int,
    val note: String = "",
)

@Entity(tableName = "delivery_orders")
data class DeliveryOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val orderNumber: String,
    val orderType: String,
    val vendorId: String?,
    val title: String,
    val subtitle: String,
    val itemsSummary: String,
    val status: String,
    val statusStep: Int, // 0=Confirmed, 1=Preparing/Assigning, 2=Out for delivery, 3=Delivered
    val pickupLabel: String,
    val dropoffAddress: String,
    val dropoffInstructions: String,
    val courierName: String,
    val courierVehicle: String,
    val subtotalCents: Int,
    val deliveryFeeCents: Int,
    val serviceFeeCents: Int,
    val discountCents: Int,
    val tipCents: Int,
    val totalCents: Int,
    val etaMinutes: Int,
    val userRating: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val remoteId: String = "",
    val syncStatus: String = SyncStatus.PENDING,
    val updatedAtRemote: Long = 0L,
)

@Entity(tableName = "saved_addresses")
data class SavedAddressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val street: String,
    val instructions: String,
    val isDefault: Boolean,
    val updatedAt: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val remoteId: String = "",
    val syncStatus: String = SyncStatus.PENDING,
    val updatedAtRemote: Long = 0L,
)

@Entity(tableName = "favorite_vendors")
data class FavoriteVendorEntity(
    @PrimaryKey val vendorId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val remoteId: String = "",
    val syncStatus: String = SyncStatus.PENDING,
)
