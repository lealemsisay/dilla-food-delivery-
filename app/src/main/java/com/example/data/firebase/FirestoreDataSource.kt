package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.db.DeliveryOrderEntity
import com.example.data.db.OrderType
import com.example.data.db.SavedAddressEntity
import com.example.data.firebase.FirestoreMappers.toAddressDoc
import com.example.data.firebase.FirestoreMappers.toFavoriteDoc
import com.example.data.firebase.FirestoreMappers.toOrderDoc
import com.example.data.firebase.FirestoreMappers.toUserProfileDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreDataSource(context: Context) {

    private val databaseId: String = context.getString(R.string.firestore_database_id)

    val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId).apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            .build()
    }

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing cloud data")

    // ---------- User Profile ----------
    fun observeUserProfile(uid: String): Flow<Result<UserProfileDoc?>> =
        db.collection(COL_USERS)
            .document(uid)
            .snapshots()
            .map { snap ->
                Result.success(if (snap.exists()) snap.toUserProfileDoc() else null)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "$COL_USERS/$uid")
                emit(Result.failure(e))
            }

    suspend fun ensureUserProfile(user: AuthUser): Result<UserProfileDoc> {
        val path = "$COL_USERS/${user.uid}"
        return try {
            val docRef = db.collection(COL_USERS).document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = FirestoreMappers.userCreateMap(
                    uid = user.uid,
                    displayName = user.displayName,
                    email = user.email,
                    photoUrl = user.photoUrl,
                )
                docRef.set(payload).await()
                val created = docRef.get().await()
                Result.success(created.toUserProfileDoc())
            } else {
                val updatePayload = FirestoreMappers.userUpdateMap(
                    displayName = user.displayName,
                    photoUrl = user.photoUrl,
                    phone = null,
                    markSynced = true,
                )
                docRef.update(updatePayload).await()
                Result.success(snap.toUserProfileDoc())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markUserLastSynced(uid: String): Result<Unit> {
        val path = "$COL_USERS/$uid"
        return try {
            db.collection(COL_USERS).document(uid)
                .update(
                    mapOf(
                        "lastSyncedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------- Orders ----------
    suspend fun fetchUserOrders(uid: String): Result<List<OrderDoc>> = try {
        val querySnap = db.collection(COL_ORDERS)
            .whereEqualTo("userId", uid)
            .get()
            .await()
        Result.success(querySnap.documents.map { it.toOrderDoc() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_ORDERS)
        Result.failure(e)
    }

    suspend fun upsertOrder(order: DeliveryOrderEntity, uid: String): Result<String> {
        val remoteId = order.remoteId.ifBlank {
            "ord_${order.orderNumber.replace(Regex("[^A-Za-z0-9_-]"), "")}_${UUID.randomUUID().toString().take(8)}"
        }
        val path = "$COL_ORDERS/$remoteId"
        return try {
            requireUserId()
            val docRef = db.collection(COL_ORDERS).document(remoteId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val resolvedOwnerId = order.vendorId?.takeIf { it.isNotBlank() }?.let { vendorId ->
                    runCatching {
                        val restSnap = db.collection(COL_RESTAURANTS).document(vendorId).get().await()
                        if (restSnap.exists()) restSnap.getString("ownerId")?.takeIf { it.isNotBlank() } else null
                    }.getOrNull()
                }
                val createMap = buildMap<String, Any> {
                    put("userId", uid)
                    put("orderNumber", order.orderNumber.take(32))
                    put("orderType", order.orderType.take(16))
                    order.vendorId?.takeIf { it.isNotBlank() }?.let { put("vendorId", it.take(128)) }
                    resolvedOwnerId?.let { put("restaurantOwnerId", it.take(128)) }
                    put("title", order.title.ifBlank { "SwiftDrop Order" }.take(140))
                    put("subtitle", order.subtitle.take(160))
                    put("itemsSummary", order.itemsSummary.take(1000))
                    put("status", "CONFIRMED")
                    put("statusStep", 0)
                    put("pickupLabel", order.pickupLabel.ifBlank { "Pickup" }.take(200))
                    put("dropoffAddress", order.dropoffAddress.ifBlank { "Drop-off" }.take(260))
                    put("dropoffInstructions", order.dropoffInstructions.take(300))
                    put("courierName", order.courierName.take(100))
                    put("courierVehicle", order.courierVehicle.take(100))
                    put("subtotalCents", order.subtotalCents.coerceAtLeast(0))
                    put("deliveryFeeCents", order.deliveryFeeCents.coerceAtLeast(0))
                    put("serviceFeeCents", order.serviceFeeCents.coerceAtLeast(0))
                    put("discountCents", order.discountCents.coerceAtLeast(0))
                    put("tipCents", order.tipCents.coerceAtLeast(0))
                    put("totalCents", order.totalCents.coerceAtLeast(0))
                    put("etaMinutes", order.etaMinutes.coerceIn(0, 240))
                    put("userRating", 0)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createMap).await()
                if (order.orderType == OrderType.PARCEL) {
                    upsertParcelMetadata(remoteId, order, uid)
                }
                if (order.status != "CONFIRMED" || order.statusStep != 0 || order.userRating != 0) {
                    docRef.update(
                        mapOf(
                            "status" to order.status,
                            "statusStep" to order.statusStep.coerceIn(0, 3),
                            "etaMinutes" to order.etaMinutes.coerceIn(0, 240),
                            "userRating" to order.userRating.coerceIn(0, 5),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            } else {
                docRef.update(
                    mapOf(
                        "status" to order.status,
                        "statusStep" to order.statusStep.coerceIn(0, 3),
                        "etaMinutes" to order.etaMinutes.coerceIn(0, 240),
                        "userRating" to order.userRating.coerceIn(0, 5),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(remoteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun upsertParcelMetadata(orderRemoteId: String, order: DeliveryOrderEntity, uid: String) {
        val parcelId = "parcel_$orderRemoteId"
        val docRef = db.collection(COL_PARCELS).document(parcelId)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val data = mapOf(
                "userId" to uid,
                "orderId" to orderRemoteId,
                "pickupAddress" to order.pickupLabel.ifBlank { "Pickup Point" }.take(260),
                "dropoffAddress" to order.dropoffAddress.ifBlank { "Drop-off Address" }.take(260),
                "recipientName" to order.itemsSummary.substringBefore(" · ").removePrefix("To: ").take(100),
                "packageNote" to order.dropoffInstructions.take(300),
                "size" to order.title.substringAfter("· ", "Standard").take(40),
                "speed" to order.subtitle.substringBefore(" courier").ifBlank { "Express" }.take(40),
                "priceCents" to order.totalCents.coerceAtLeast(0),
                "status" to "CONFIRMED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(data).await()
        }
    }

    suspend fun upsertReview(orderRemoteId: String, vendorId: String?, rating: Int, uid: String): Result<Unit> {
        val reviewId = "rev_${uid}_${orderRemoteId}".take(128)
        val path = "$COL_REVIEWS/$reviewId"
        return try {
            val docRef = db.collection(COL_REVIEWS).document(reviewId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("orderId", orderRemoteId)
                    vendorId?.takeIf { it.isNotBlank() }?.let { put("vendorId", it.take(128)) }
                    put("rating", rating.coerceIn(1, 5))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "rating" to rating.coerceIn(1, 5),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---------- Addresses ----------
    suspend fun fetchUserAddresses(uid: String): Result<List<AddressDoc>> = try {
        val snap = db.collection(COL_ADDRESSES)
            .whereEqualTo("userId", uid)
            .get()
            .await()
        Result.success(snap.documents.map { it.toAddressDoc() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_ADDRESSES)
        Result.failure(e)
    }

    suspend fun upsertAddress(address: SavedAddressEntity, uid: String): Result<String> {
        val remoteId = address.remoteId.ifBlank {
            "addr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        val path = "$COL_ADDRESSES/$remoteId"
        return try {
            val docRef = db.collection(COL_ADDRESSES).document(remoteId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "label" to address.label.ifBlank { "Saved Place" }.take(60),
                        "street" to address.street.ifBlank { "Address" }.take(260),
                        "instructions" to address.instructions.take(300),
                        "defaultAddress" to address.isDefault,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "label" to address.label.ifBlank { "Saved Place" }.take(60),
                        "street" to address.street.ifBlank { "Address" }.take(260),
                        "instructions" to address.instructions.take(300),
                        "defaultAddress" to address.isDefault,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(remoteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(remoteId: String): Result<Unit> {
        if (remoteId.isBlank()) return Result.success(Unit)
        val path = "$COL_ADDRESSES/$remoteId"
        return try {
            db.collection(COL_ADDRESSES).document(remoteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---------- Favorites (deterministic ID prevents duplicates) ----------
    suspend fun fetchUserFavorites(uid: String): Result<List<FavoriteDoc>> = try {
        val snap = db.collection(COL_FAVORITES)
            .whereEqualTo("userId", uid)
            .get()
            .await()
        Result.success(snap.documents.map { it.toFavoriteDoc() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_FAVORITES)
        Result.failure(e)
    }

    suspend fun addFavorite(vendorId: String, uid: String): Result<String> {
        val docId = "${uid}_${vendorId}"
        val path = "$COL_FAVORITES/$docId"
        return try {
            db.collection(COL_FAVORITES).document(docId).set(
                mapOf(
                    "userId" to uid,
                    "vendorId" to vendorId,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFavorite(vendorId: String, uid: String): Result<Unit> {
        val docId = "${uid}_${vendorId}"
        val path = "$COL_FAVORITES/$docId"
        return try {
            db.collection(COL_FAVORITES).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---------- Free Profile Photo Storage (userMedia collection, no paid Storage bucket needed) ----------
    suspend fun uploadProfilePhoto(uid: String, dataUri: String, sizeBytes: Int): Result<Unit> {
        val path = "$COL_USER_MEDIA/$uid"
        return try {
            requireUserId()
            db.collection(COL_USER_MEDIA).document(uid).set(
                mapOf(
                    "userId" to uid,
                    "contentType" to "image/jpeg",
                    "sizeBytes" to sizeBytes,
                    "dataUri" to dataUri,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchProfilePhoto(uid: String): Result<String?> {
        val path = "$COL_USER_MEDIA/$uid"
        return try {
            val snap = db.collection(COL_USER_MEDIA).document(uid).get().await()
            Result.success(if (snap.exists()) snap.getString("dataUri") else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProfilePhoto(uid: String): Result<Unit> {
        val path = "$COL_USER_MEDIA/$uid"
        return try {
            db.collection(COL_USER_MEDIA).document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COL_USERS = "users"
        const val COL_RESTAURANTS = "restaurants"
        const val COL_ORDERS = "orders"
        const val COL_ORDER_ITEMS = "orderItems"
        const val COL_ADDRESSES = "addresses"
        const val COL_FAVORITES = "favorites"
        const val COL_PARCELS = "parcels"
        const val COL_REVIEWS = "reviews"
        const val COL_NOTIFICATIONS = "notifications"
        const val COL_USER_MEDIA = "userMedia"
    }
}
