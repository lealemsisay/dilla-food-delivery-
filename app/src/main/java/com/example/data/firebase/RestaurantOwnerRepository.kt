package com.example.data.firebase

import android.net.Uri
import com.example.data.firebase.FirestoreMappers.toOrderDoc
import com.example.data.firebase.OwnerMappers.toMenuItemDoc
import com.example.data.firebase.OwnerMappers.toMenuItemMediaDoc
import com.example.data.firebase.OwnerMappers.toRestaurantDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class RestaurantOwnerRepository(
    private val firestoreDataSource: FirestoreDataSource,
    private val imageStore: ProfileImageStore,
) {
    private val db: FirebaseFirestore get() = firestoreDataSource.db

    private fun requireOwnerUid(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("You must be signed in as a Restaurant Owner.")

    fun observeOwnedRestaurants(ownerUid: String): Flow<Result<List<RestaurantDoc>>> =
        db.collection(COL_RESTAURANTS)
            .whereEqualTo("ownerId", ownerUid)
            .snapshots()
            .map { snap -> Result.success(snap.documents.map { it.toRestaurantDoc() }) }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_RESTAURANTS)
                emit(Result.failure(e))
            }

    fun observeMenuItems(restaurantId: String): Flow<Result<List<MenuItemDoc>>> =
        db.collection(COL_MENU_ITEMS)
            .whereEqualTo("restaurantId", restaurantId)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents.map { it.toMenuItemDoc() }.sortedBy { it.name.lowercase() }
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_MENU_ITEMS)
                emit(Result.failure(e))
            }

    fun observeMenuItemMedia(restaurantId: String): Flow<Result<Map<String, ByteArray>>> =
        db.collection(COL_MENU_ITEM_MEDIA)
            .whereEqualTo("restaurantId", restaurantId)
            .snapshots()
            .map { snap ->
                val map = buildMap<String, ByteArray> {
                    snap.documents.forEach { doc ->
                        val media = doc.toMenuItemMediaDoc()
                        imageStore.decodeDataUriToBytes(media.dataUri)?.let { bytes ->
                            put(media.menuItemId.ifBlank { media.id }, bytes)
                        }
                    }
                }
                Result.success(map)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_MENU_ITEM_MEDIA)
                emit(Result.failure(e))
            }

    fun observeRestaurantOrders(ownerUid: String): Flow<Result<List<OrderDoc>>> =
        db.collection(COL_ORDERS)
            .whereEqualTo("restaurantOwnerId", ownerUid)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents
                    .map { it.toOrderDoc() }
                    .sortedByDescending { it.createdAtMillis }
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_ORDERS)
                emit(Result.failure(e))
            }

    suspend fun updateRestaurantProfile(
        restaurant: RestaurantDoc,
        name: String,
        category: String,
        tagline: String,
        etaMinutes: Int,
        deliveryFeeCents: Int,
        open: Boolean,
        imageUrl: String?,
    ): Result<Unit> {
        val path = "$COL_RESTAURANTS/${restaurant.id}"
        return try {
            val uid = requireOwnerUid()
            require(OwnerValidators.canOwnerManageRestaurant(uid, restaurant.ownerId)) {
                "Not authorized to update this restaurant."
            }
            val payload = buildMap<String, Any> {
                put("name", name.trim().ifBlank { restaurant.name }.take(120))
                put("category", category.trim().ifBlank { restaurant.category }.take(40))
                put("tagline", tagline.trim().take(240))
                put("etaMinutes", etaMinutes.coerceIn(1, 180))
                put("deliveryFeeCents", deliveryFeeCents.coerceIn(0, 50_000))
                put("open", open)
                imageUrl?.trim()?.takeIf { it.isNotBlank() }?.let { put("imageUrl", it.take(500)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection(COL_RESTAURANTS).document(restaurant.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createMenuItem(
        restaurant: RestaurantDoc,
        name: String,
        description: String,
        priceCents: Int,
        available: Boolean,
        imageUrl: String? = null,
    ): Result<String> {
        val itemId = "item_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COL_MENU_ITEMS/$itemId"
        return try {
            val uid = requireOwnerUid()
            require(OwnerValidators.canOwnerManageRestaurant(uid, restaurant.ownerId)) {
                "Not authorized to add items to this restaurant."
            }
            val payload = buildMap<String, Any> {
                put("restaurantId", restaurant.id)
                put("ownerId", uid)
                put("name", name.trim().take(120))
                put("description", description.trim().take(300))
                put("priceCents", priceCents.coerceIn(0, 500_000))
                imageUrl?.trim()?.takeIf { it.isNotBlank() }?.let { put("imageUrl", it.take(500)) }
                put("available", available)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection(COL_MENU_ITEMS).document(itemId).set(payload).await()
            Result.success(itemId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMenuItem(
        item: MenuItemDoc,
        name: String,
        description: String,
        priceCents: Int,
        available: Boolean,
        imageUrl: String? = null,
    ): Result<Unit> {
        val path = "$COL_MENU_ITEMS/${item.id}"
        return try {
            val uid = requireOwnerUid()
            require(OwnerValidators.canOwnerManageRestaurant(uid, item.ownerId)) {
                "Not authorized to edit this menu item."
            }
            val payload = buildMap<String, Any> {
                put("name", name.trim().take(120))
                put("description", description.trim().take(300))
                put("priceCents", priceCents.coerceIn(0, 500_000))
                imageUrl?.trim()?.takeIf { it.isNotBlank() }?.let { put("imageUrl", it.take(500)) }
                put("available", available)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection(COL_MENU_ITEMS).document(item.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMenuItemAvailability(item: MenuItemDoc, available: Boolean): Result<Unit> {
        val path = "$COL_MENU_ITEMS/${item.id}"
        return try {
            val uid = requireOwnerUid()
            require(OwnerValidators.canOwnerManageRestaurant(uid, item.ownerId)) {
                "Not authorized to modify this menu item."
            }
            db.collection(COL_MENU_ITEMS).document(item.id).update(
                mapOf(
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMenuItem(item: MenuItemDoc): Result<Unit> {
        val path = "$COL_MENU_ITEMS/${item.id}"
        return try {
            val uid = requireOwnerUid()
            require(OwnerValidators.canOwnerManageRestaurant(uid, item.ownerId)) {
                "Not authorized to delete this menu item."
            }
            runCatching {
                db.collection(COL_MENU_ITEM_MEDIA).document(item.id).delete().await()
            }
            db.collection(COL_MENU_ITEMS).document(item.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Uploads a compressed JPEG food image into free Firestore `menuItemMedia/{menuItemId}`
     * (no paid Firebase Storage bucket required).
     */
    suspend fun uploadMenuItemImage(
        item: MenuItemDoc,
        sourceUri: Uri,
    ): Result<ByteArray> {
        val path = "$COL_MENU_ITEM_MEDIA/${item.id}"
        return try {
            val uid = requireOwnerUid()
            require(OwnerValidators.canOwnerManageRestaurant(uid, item.ownerId)) {
                "Not authorized to upload images for this menu item."
            }
            val (bytes, dataUri) = imageStore.compressUriToJpegDataUri(sourceUri, maxDim = 360).getOrThrow()
            db.collection(COL_MENU_ITEM_MEDIA).document(item.id).set(
                mapOf(
                    "menuItemId" to item.id,
                    "restaurantId" to item.restaurantId,
                    "ownerId" to uid,
                    "contentType" to "image/jpeg",
                    "sizeBytes" to bytes.size,
                    "dataUri" to dataUri,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(
        order: OrderDoc,
        transition: OwnerOrderTransition,
    ): Result<Unit> {
        val path = "$COL_ORDERS/${order.id}"
        return try {
            val uid = requireOwnerUid()
            require(OwnerValidators.canOwnerManageOrder(uid, order.restaurantOwnerId)) {
                "Not authorized to update this order."
            }
            db.collection(COL_ORDERS).document(order.id).update(
                mapOf(
                    "status" to transition.status,
                    "statusStep" to transition.statusStep.coerceIn(0, 3),
                    "etaMinutes" to transition.etaMinutes.coerceIn(0, 240),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COL_RESTAURANTS = "restaurants"
        const val COL_MENU_ITEMS = "menuItems"
        const val COL_MENU_ITEM_MEDIA = "menuItemMedia"
        const val COL_ORDERS = "orders"
    }
}
