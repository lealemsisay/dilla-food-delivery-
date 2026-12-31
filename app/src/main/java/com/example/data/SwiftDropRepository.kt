package com.example.data

import android.net.Uri
import com.example.data.db.CartItemEntity
import com.example.data.db.DeliveryOrderEntity
import com.example.data.db.FavoriteVendorEntity
import com.example.data.db.OrderStatus
import com.example.data.db.OrderType
import com.example.data.db.SavedAddressEntity
import com.example.data.db.SwiftDropDao
import com.example.data.firebase.AuthUser
import com.example.data.firebase.FirestoreDataSource
import com.example.data.firebase.ProfileImageStore
import com.example.data.firebase.SyncManager
import com.example.data.firebase.SyncSnapshot
import com.example.data.firebase.SyncStatus
import com.example.data.firebase.UserProfileDoc
import com.example.data.model.DeliveryCatalog
import com.example.data.model.MenuItem
import com.example.data.model.OrderCalculator
import com.example.data.model.ParcelSize
import com.example.data.model.ParcelSpeed
import com.example.data.model.Vendor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class SwiftDropRepository(
    private val dao: SwiftDropDao,
    private val firestore: FirestoreDataSource? = null,
    private val syncManager: SyncManager? = null,
    private val profileImageStore: ProfileImageStore? = null,
) {

    val cartFlow: Flow<List<CartItemEntity>> = dao.observeCart()
    val ordersFlow: Flow<List<DeliveryOrderEntity>> = dao.observeOrders()
    val addressesFlow: Flow<List<SavedAddressEntity>> = dao.observeAddresses()
    val favoriteIdsFlow: Flow<Set<String>> = dao.observeFavoriteIds().map { it.toSet() }
    val pendingSyncCountFlow: Flow<Int> = dao.observePendingSyncCount()
    val syncState: StateFlow<SyncSnapshot>? get() = syncManager?.syncState

    fun observeUserProfile(uid: String): Flow<Result<UserProfileDoc?>> =
        firestore?.observeUserProfile(uid) ?: flowOf(Result.success(null))

    fun updateOnlineStatus(online: Boolean) {
        syncManager?.updateOnlineStatus(online)
    }

    suspend fun syncWithCloud(user: AuthUser): Result<Unit> =
        syncManager?.syncAll(user) ?: Result.success(Unit)

    fun loadLocalProfilePhotoBytes(uid: String): ByteArray? =
        profileImageStore?.loadLocalBytes(uid)

    suspend fun fetchAndCacheProfilePhoto(uid: String): ByteArray? {
        val store = profileImageStore ?: return null
        val local = store.loadLocalBytes(uid)
        val remoteUri = firestore?.fetchProfilePhoto(uid)?.getOrNull()
        val remoteBytes = store.decodeDataUriToBytes(remoteUri)
        return if (remoteBytes != null) {
            store.saveLocalBytes(uid, remoteBytes)
            remoteBytes
        } else {
            local
        }
    }

    suspend fun saveProfilePhoto(uid: String, sourceUri: Uri): Result<ByteArray> {
        val store = profileImageStore
            ?: return Result.failure(IllegalStateException("Image store unavailable"))
        val compressed = store.compressAndCache(uid, sourceUri).getOrElse { return Result.failure(it) }
        val uploadRes = firestore?.uploadProfilePhoto(
            uid = uid,
            dataUri = compressed.dataUri,
            sizeBytes = compressed.bytes.size,
        )
        return if (uploadRes == null || uploadRes.isSuccess) {
            Result.success(compressed.bytes)
        } else {
            // Keep locally cached copy even if offline; surface sync message
            Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("Saved locally; cloud sync pending"))
        }
    }

    suspend fun removeProfilePhoto(uid: String): Result<Unit> {
        profileImageStore?.deleteLocal(uid)
        return firestore?.deleteProfilePhoto(uid) ?: Result.success(Unit)
    }

    private val couriers = listOf(
        "Dawit B." to "Electric Scooter · EV-402",
        "Maya T." to "Compact Bike · SW-119",
        "Samuel K." to "City Hatchback · SD-884",
        "Hanna G." to "E-Bike · EB-207",
    )

    suspend fun ensureSeededAddresses(ownerUid: String = "") {
        if (dao.countAddresses() == 0) {
            dao.insertAddress(
                SavedAddressEntity(
                    label = "Home",
                    street = "742 Cedar Grove Ave, Apt 4B",
                    instructions = "Leave by front lobby bench",
                    isDefault = true,
                    ownerUid = ownerUid,
                    syncStatus = SyncStatus.PENDING,
                ),
            )
            dao.insertAddress(
                SavedAddressEntity(
                    label = "Office",
                    street = "120 Market Plaza, Floor 6",
                    instructions = "Call reception on arrival",
                    isDefault = false,
                    ownerUid = ownerUid,
                    syncStatus = SyncStatus.PENDING,
                ),
            )
        }
    }

    suspend fun addToCart(vendor: Vendor, item: MenuItem, note: String = "", clearIfDifferentVendor: Boolean = false): Boolean {
        val current = dao.observeCart().first()
        val hasDifferentVendor = current.isNotEmpty() && current.first().vendorId != vendor.id
        if (hasDifferentVendor && !clearIfDifferentVendor) {
            return false
        }
        if (hasDifferentVendor) {
            dao.clearCart()
        }
        val existing = dao.getCartItem(item.id)
        val mergedNote = note.ifBlank { existing?.note.orEmpty() }
        dao.upsertCartItem(
            CartItemEntity(
                itemId = item.id,
                vendorId = vendor.id,
                vendorName = vendor.name,
                name = item.name,
                unitPriceCents = item.priceCents,
                quantity = (existing?.quantity ?: 0) + 1,
                note = mergedNote,
            ),
        )
        return true
    }

    suspend fun updateCartQuantity(itemId: String, delta: Int) {
        val existing = dao.getCartItem(itemId) ?: return
        val next = existing.quantity + delta
        if (next <= 0) {
            dao.removeCartItem(itemId)
        } else {
            dao.upsertCartItem(existing.copy(quantity = next.coerceAtMost(20)))
        }
    }

    suspend fun removeCartItem(itemId: String) = dao.removeCartItem(itemId)
    suspend fun clearCart() = dao.clearCart()

    suspend fun placeFoodOrder(
        address: SavedAddressEntity,
        dropoffInstructions: String,
        promoRaw: String,
        tipCents: Int,
        ownerUid: String = "",
    ): DeliveryOrderEntity? {
        val items = dao.observeCart().first()
        if (items.isEmpty()) return null
        val vendor = DeliveryCatalog.vendorById(items.first().vendorId)
        val baseDeliveryFee = vendor?.deliveryFeeCents ?: 199
        val breakdown = OrderCalculator.calculateCartTotals(
            items = items,
            baseDeliveryFeeCents = baseDeliveryFee,
            promoRaw = promoRaw,
            tipCents = tipCents,
        )
        val (courierName, courierVehicle) = couriers[(System.currentTimeMillis() % couriers.size).toInt()]
        val orderNum = "SD-${(1000..9999).random()}"
        val summary = items.joinToString(" · ") { "${it.quantity}× ${it.name}" }
        val order = DeliveryOrderEntity(
            orderNumber = orderNum,
            orderType = OrderType.FOOD,
            vendorId = vendor?.id,
            title = vendor?.name ?: items.first().vendorName,
            subtitle = "${items.sumOf { it.quantity }} items · Food delivery",
            itemsSummary = summary,
            status = OrderStatus.CONFIRMED,
            statusStep = 0,
            pickupLabel = vendor?.name ?: "Partner Kitchen",
            dropoffAddress = "${address.label} · ${address.street}",
            dropoffInstructions = dropoffInstructions.ifBlank { address.instructions },
            courierName = courierName,
            courierVehicle = courierVehicle,
            subtotalCents = breakdown.subtotalCents,
            deliveryFeeCents = breakdown.deliveryFeeCents,
            serviceFeeCents = breakdown.serviceFeeCents,
            discountCents = breakdown.discountCents,
            tipCents = breakdown.tipCents,
            totalCents = breakdown.totalCents,
            etaMinutes = vendor?.etaMinutes ?: 25,
            ownerUid = ownerUid,
            syncStatus = SyncStatus.PENDING,
        )
        val id = dao.insertOrder(order)
        dao.clearCart()
        return order.copy(id = id)
    }

    suspend fun bookParcelCourier(
        pickupAddress: String,
        dropoffAddress: String,
        recipientName: String,
        packageNote: String,
        size: ParcelSize,
        speed: ParcelSpeed,
        ownerUid: String = "",
    ): DeliveryOrderEntity {
        val total = OrderCalculator.estimateParcelCents(size, speed)
        val (courierName, courierVehicle) = couriers[((System.currentTimeMillis() + 1) % couriers.size).toInt()]
        val orderNum = "PX-${(1000..9999).random()}"
        val order = DeliveryOrderEntity(
            orderNumber = orderNum,
            orderType = OrderType.PARCEL,
            vendorId = null,
            title = "Express Parcel · ${size.label}",
            subtitle = "${speed.label} courier · ${speed.etaLabel}",
            itemsSummary = buildString {
                append("To: ${recipientName.ifBlank { "Recipient" }}")
                if (packageNote.isNotBlank()) append(" · $packageNote")
            },
            status = OrderStatus.CONFIRMED,
            statusStep = 0,
            pickupLabel = pickupAddress.ifBlank { "Pickup Point" },
            dropoffAddress = dropoffAddress.ifBlank { "Drop-off Address" },
            dropoffInstructions = packageNote,
            courierName = courierName,
            courierVehicle = courierVehicle,
            subtotalCents = total,
            deliveryFeeCents = 0,
            serviceFeeCents = 0,
            discountCents = 0,
            tipCents = 0,
            totalCents = total,
            etaMinutes = speed.etaMinutes,
            ownerUid = ownerUid,
            syncStatus = SyncStatus.PENDING,
        )
        val id = dao.insertOrder(order)
        return order.copy(id = id)
    }

    suspend fun advanceOrderStep(orderId: Long) {
        val order = dao.getOrderById(orderId) ?: return
        if (order.status == OrderStatus.CANCELLED || order.status == OrderStatus.DELIVERED) return
        val nextStep = (order.statusStep + 1).coerceAtMost(3)
        val nextStatus = when (nextStep) {
            1 -> OrderStatus.PREPARING
            2 -> OrderStatus.PICKED_UP
            else -> OrderStatus.DELIVERED
        }
        val nextEta = when (nextStep) {
            1 -> (order.etaMinutes - 6).coerceAtLeast(10)
            2 -> (order.etaMinutes / 2).coerceAtLeast(5)
            else -> 0
        }
        dao.updateOrderProgress(orderId, nextStatus, nextStep, nextEta)
    }

    suspend fun cancelOrder(orderId: Long) {
        dao.updateOrderProgress(orderId, OrderStatus.CANCELLED, 0, 0)
    }

    suspend fun rateOrder(orderId: Long, rating: Int) {
        dao.rateOrder(orderId, rating.coerceIn(1, 5))
    }

    suspend fun reorderFrom(order: DeliveryOrderEntity): Int {
        val vendorId = order.vendorId ?: return 0
        val vendor = DeliveryCatalog.vendorById(vendorId) ?: return 0
        dao.clearCart()
        var added = 0
        order.itemsSummary.split(" · ").forEach { token ->
            val parts = token.split("× ", limit = 2)
            if (parts.size == 2) {
                val qty = parts[0].trim().toIntOrNull()?.coerceIn(1, 10) ?: 1
                val name = parts[1].trim()
                val menuItem = vendor.menu.firstOrNull { it.name.equals(name, ignoreCase = true) }
                if (menuItem != null) {
                    dao.upsertCartItem(
                        CartItemEntity(
                            itemId = menuItem.id,
                            vendorId = vendor.id,
                            vendorName = vendor.name,
                            name = menuItem.name,
                            unitPriceCents = menuItem.priceCents,
                            quantity = qty,
                        ),
                    )
                    added += qty
                }
            }
        }
        return added
    }

    suspend fun toggleFavorite(vendorId: String, currentlyFavorite: Boolean, ownerUid: String = "") {
        if (currentlyFavorite) {
            dao.removeFavorite(vendorId)
            if (ownerUid.isNotBlank()) {
                syncManager?.removeRemoteFavoriteIfOnline(vendorId, ownerUid)
            }
        } else {
            dao.addFavorite(
                FavoriteVendorEntity(
                    vendorId = vendorId,
                    ownerUid = ownerUid,
                    syncStatus = SyncStatus.PENDING,
                ),
            )
        }
    }

    suspend fun addAddress(
        label: String,
        street: String,
        instructions: String,
        makeDefault: Boolean,
        ownerUid: String = "",
    ) {
        val id = dao.insertAddress(
            SavedAddressEntity(
                label = label.ifBlank { "Saved Place" },
                street = street.trim(),
                instructions = instructions.trim(),
                isDefault = makeDefault,
                updatedAt = System.currentTimeMillis(),
                ownerUid = ownerUid,
                syncStatus = SyncStatus.PENDING,
            ),
        )
        if (makeDefault) {
            dao.setDefaultAddress(id)
        }
    }

    suspend fun setDefaultAddress(addressId: Long) = dao.setDefaultAddress(addressId)

    suspend fun deleteAddress(addressId: Long) {
        val existing = dao.getAddressById(addressId)
        dao.deleteAddress(addressId)
        if (existing != null && existing.remoteId.isNotBlank()) {
            syncManager?.deleteRemoteAddressIfSynced(existing.remoteId)
        }
    }
}
