package com.example.data.firebase

import com.example.data.firebase.AdminMappers.toAdminAuditLogDoc
import com.example.data.firebase.AdminMappers.toRestaurantApplicationDoc
import com.example.data.firebase.AdminMappers.toRiderApplicationDoc
import com.example.data.firebase.FirestoreMappers.toOrderDoc
import com.example.data.firebase.FirestoreMappers.toUserProfileDoc
import com.example.data.firebase.OwnerMappers.toMenuItemDoc
import com.example.data.firebase.OwnerMappers.toRestaurantDoc
import com.example.data.firebase.RiderMappers.toRiderProfileDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore repository exclusively for authorized ADMINISTRATOR workflows.
 * All privileged operations rely strictly on Firestore server-side isAdmin() checks,
 * protect administrator accounts, and append immutable records to adminAuditLogs.
 */
class AdministratorRepository(
    private val firestoreDataSource: FirestoreDataSource,
) {
    private val db: FirebaseFirestore get() = firestoreDataSource.db

    private fun requireAdminUid(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("You must be signed in as an Administrator.")

    fun observeHasAdminDoc(uid: String): Flow<Boolean> =
        db.collection(COL_ADMINS)
            .document(uid)
            .snapshots()
            .map { snap -> snap.exists() }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(false)
            }

    fun observeAllUsers(): Flow<Result<List<UserProfileDoc>>> =
        db.collection(COL_USERS)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents
                    .map { it.toUserProfileDoc() }
                    .sortedByDescending { it.createdAtMillis }
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_USERS)
                emit(Result.failure(e))
            }

    fun observeAllRestaurants(): Flow<Result<List<RestaurantDoc>>> =
        db.collection(COL_RESTAURANTS)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents
                    .map { it.toRestaurantDoc() }
                    .sortedBy { it.name.lowercase() }
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_RESTAURANTS)
                emit(Result.failure(e))
            }

    fun observeMenuItemsForRestaurant(restaurantId: String): Flow<Result<List<MenuItemDoc>>> =
        db.collection(COL_MENU_ITEMS)
            .whereEqualTo("restaurantId", restaurantId)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents
                    .map { it.toMenuItemDoc() }
                    .sortedBy { it.name.lowercase() }
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_MENU_ITEMS)
                emit(Result.failure(e))
            }

    fun observeAllOrders(): Flow<Result<List<OrderDoc>>> =
        db.collection(COL_ORDERS)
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

    fun observeAllRiderProfiles(): Flow<Result<List<RiderProfileDoc>>> =
        db.collection(COL_RIDER_PROFILES)
            .snapshots()
            .map { snap -> Result.success(snap.documents.map { it.toRiderProfileDoc() }) }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_RIDER_PROFILES)
                emit(Result.failure(e))
            }

    fun observeRestaurantApplications(): Flow<Result<List<RestaurantApplicationDoc>>> =
        db.collection(COL_RESTAURANT_APPS)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents
                    .map { it.toRestaurantApplicationDoc() }
                    .sortedWith(compareBy<RestaurantApplicationDoc> { it.parsedStatus != ApplicationStatus.PENDING }.thenByDescending { it.createdAtMillis })
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_RESTAURANT_APPS)
                emit(Result.failure(e))
            }

    fun observeRiderApplications(): Flow<Result<List<RiderApplicationDoc>>> =
        db.collection(COL_RIDER_APPS)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents
                    .map { it.toRiderApplicationDoc() }
                    .sortedWith(compareBy<RiderApplicationDoc> { it.parsedStatus != ApplicationStatus.PENDING }.thenByDescending { it.createdAtMillis })
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_RIDER_APPS)
                emit(Result.failure(e))
            }

    fun observeAuditLogs(): Flow<Result<List<AdminAuditLogDoc>>> =
        db.collection(COL_AUDIT_LOGS)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents
                    .map { it.toAdminAuditLogDoc() }
                    .sortedByDescending { it.createdAtMillis }
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_AUDIT_LOGS)
                emit(Result.failure(e))
            }

    private fun WriteBatch.appendAuditLog(
        actorUid: String,
        action: String,
        targetType: String,
        targetId: String,
        summary: String,
        metadataNote: String = "",
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val payload = buildMap<String, Any> {
            put("actorUid", actorUid)
            put("action", action.take(64))
            put("targetType", targetType.take(40))
            put("targetId", targetId.take(128))
            put("summary", summary.take(300))
            metadataNote.trim().takeIf { it.isNotBlank() }?.let { put("metadataNote", it.take(300)) }
            put("createdAt", FieldValue.serverTimestamp())
        }
        set(db.collection(COL_AUDIT_LOGS).document(logId), payload)
    }

    suspend fun setUserSuspended(
        target: UserProfileDoc,
        suspend: Boolean,
        reason: String = "",
    ): Result<Unit> {
        val path = "$COL_USERS/${target.uid}"
        return try {
            val actorUid = requireAdminUid()
            require(AdminValidators.canModifyUserAccount(actorUid, target)) {
                "Administrator accounts and your own account cannot be modified here."
            }
            val newStatus = if (suspend) AccountStatus.SUSPENDED else AccountStatus.ACTIVE
            val batch = db.batch()
            batch.update(
                db.collection(COL_USERS).document(target.uid),
                mapOf(
                    "accountStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.appendAuditLog(
                actorUid = actorUid,
                action = if (suspend) "SUSPEND_USER" else "REACTIVATE_USER",
                targetType = "USER",
                targetId = target.uid,
                summary = "${if (suspend) "Suspended" else "Reactivated"} ${target.displayName.ifBlank { target.uid }} (${target.parsedRole.label})",
                metadataNote = reason,
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setRestaurantSuspended(
        restaurant: RestaurantDoc,
        suspend: Boolean,
        reason: String = "",
    ): Result<Unit> {
        val path = "$COL_RESTAURANTS/${restaurant.id}"
        return try {
            val actorUid = requireAdminUid()
            val updates = if (suspend) {
                mapOf(
                    "suspended" to true,
                    "open" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            } else {
                mapOf(
                    "suspended" to false,
                    "open" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            val batch = db.batch()
            batch.update(db.collection(COL_RESTAURANTS).document(restaurant.id), updates)
            batch.appendAuditLog(
                actorUid = actorUid,
                action = if (suspend) "SUSPEND_RESTAURANT" else "REACTIVATE_RESTAURANT",
                targetType = "RESTAURANT",
                targetId = restaurant.id,
                summary = "${if (suspend) "Suspended" else "Reactivated"} restaurant ${restaurant.name}",
                metadataNote = reason,
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewRestaurantApplication(
        app: RestaurantApplicationDoc,
        approve: Boolean,
        note: String,
    ): Result<Unit> {
        val path = "$COL_RESTAURANT_APPS/${app.id}"
        return try {
            val actorUid = requireAdminUid()
            require(app.parsedStatus == ApplicationStatus.PENDING) {
                "This application has already been reviewed."
            }
            require(app.userId != actorUid) {
                "Administrators cannot approve their own applications."
            }
            val batch = db.batch()
            val appUpdate = buildMap<String, Any> {
                put("status", if (approve) ApplicationStatus.APPROVED.wireValue else ApplicationStatus.REJECTED.wireValue)
                put("reviewedBy", actorUid)
                put("reviewedAt", FieldValue.serverTimestamp())
                note.trim().takeIf { it.isNotBlank() }?.let { put("reviewNote", it.take(300)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(db.collection(COL_RESTAURANT_APPS).document(app.id), appUpdate)

            if (approve) {
                val restId = "rest_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                batch.set(
                    db.collection(COL_RESTAURANTS).document(restId),
                    mapOf(
                        "ownerId" to app.userId,
                        "name" to app.restaurantName.trim().ifBlank { "Restaurant" }.take(120),
                        "category" to app.category.trim().ifBlank { "Traditional" }.take(40),
                        "tagline" to app.tagline.trim().take(240),
                        "rating" to 0.0,
                        "etaMinutes" to app.etaMinutes.coerceIn(1, 180),
                        "deliveryFeeCents" to app.deliveryFeeCents.coerceIn(0, 50_000),
                        "open" to true,
                        "suspended" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.update(
                    db.collection(COL_USERS).document(app.userId),
                    mapOf(
                        "role" to UserRole.RESTAURANT_OWNER.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.appendAuditLog(
                actorUid = actorUid,
                action = if (approve) "APPROVE_RESTAURANT_APP" else "REJECT_RESTAURANT_APP",
                targetType = "RESTAURANT_APPLICATION",
                targetId = app.id,
                summary = "${if (approve) "Approved" else "Rejected"} restaurant application ${app.restaurantName}",
                metadataNote = note,
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewRiderApplication(
        app: RiderApplicationDoc,
        approve: Boolean,
        note: String,
    ): Result<Unit> {
        val path = "$COL_RIDER_APPS/${app.id}"
        return try {
            val actorUid = requireAdminUid()
            require(app.parsedStatus == ApplicationStatus.PENDING) {
                "This application has already been reviewed."
            }
            require(app.userId != actorUid) {
                "Administrators cannot approve their own applications."
            }
            val batch = db.batch()
            val appUpdate = buildMap<String, Any> {
                put("status", if (approve) ApplicationStatus.APPROVED.wireValue else ApplicationStatus.REJECTED.wireValue)
                put("reviewedBy", actorUid)
                put("reviewedAt", FieldValue.serverTimestamp())
                note.trim().takeIf { it.isNotBlank() }?.let { put("reviewNote", it.take(300)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(db.collection(COL_RIDER_APPS).document(app.id), appUpdate)

            if (approve) {
                batch.update(
                    db.collection(COL_USERS).document(app.userId),
                    mapOf(
                        "role" to UserRole.DELIVERY_RIDER.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.appendAuditLog(
                actorUid = actorUid,
                action = if (approve) "APPROVE_RIDER_APP" else "REJECT_RIDER_APP",
                targetType = "RIDER_APPLICATION",
                targetId = app.id,
                summary = "${if (approve) "Approved" else "Rejected"} rider application ${app.fullName}",
                metadataNote = note,
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun assignRiderToOrder(
        order: OrderDoc,
        rider: UserProfileDoc,
    ): Result<Unit> {
        val path = "$COL_ORDERS/${order.id}"
        return try {
            val actorUid = requireAdminUid()
            require(AdminValidators.canAssignRider(order, rider)) {
                "Selected rider is inactive or this order is already completed/cancelled."
            }
            val batch = db.batch()
            batch.update(
                db.collection(COL_ORDERS).document(order.id),
                mapOf(
                    "riderId" to rider.uid,
                    "riderStage" to RiderStage.ASSIGNED.wireValue,
                    "courierName" to rider.displayName.ifBlank { "SwiftDrop Rider" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.appendAuditLog(
                actorUid = actorUid,
                action = "ASSIGN_RIDER",
                targetType = "ORDER",
                targetId = order.id,
                summary = "Assigned ${rider.displayName.ifBlank { rider.uid }} to order ${order.orderNumber}",
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COL_ADMINS = "admins"
        const val COL_USERS = "users"
        const val COL_RESTAURANTS = "restaurants"
        const val COL_MENU_ITEMS = "menuItems"
        const val COL_ORDERS = "orders"
        const val COL_RIDER_PROFILES = "riderProfiles"
        const val COL_RESTAURANT_APPS = "restaurantApplications"
        const val COL_RIDER_APPS = "riderApplications"
        const val COL_AUDIT_LOGS = "adminAuditLogs"
    }
}
