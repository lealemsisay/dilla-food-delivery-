package com.example.data.firebase

import com.example.data.firebase.FirestoreMappers.toOrderDoc
import com.example.data.firebase.RiderMappers.toRiderProfileDoc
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

/**
 * Firestore repository scoped strictly to the authenticated DELIVERY_RIDER.
 * Riders can only read/update orders where riderId == auth.uid and manage their own riderProfiles/{uid}.
 */
class DeliveryRiderRepository(
    private val firestoreDataSource: FirestoreDataSource,
) {
    private val db: FirebaseFirestore get() = firestoreDataSource.db

    private fun requireRiderUid(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("You must be signed in as a Delivery Rider.")

    fun observeRiderProfile(riderUid: String): Flow<Result<RiderProfileDoc?>> =
        db.collection(COL_RIDER_PROFILES)
            .document(riderUid)
            .snapshots()
            .map { snap ->
                Result.success(if (snap.exists()) snap.toRiderProfileDoc() else null)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "$COL_RIDER_PROFILES/$riderUid")
                emit(Result.failure(e))
            }

    fun observeAssignedOrders(riderUid: String): Flow<Result<List<OrderDoc>>> =
        db.collection(COL_ORDERS)
            .whereEqualTo("riderId", riderUid)
            .snapshots()
            .map { snap ->
                val sorted = snap.documents
                    .map { it.toOrderDoc() }
                    .sortedByDescending { it.updatedAtMillis.takeIf { ts -> ts > 0L } ?: it.createdAtMillis }
                Result.success(sorted)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_ORDERS)
                emit(Result.failure(e))
            }

    suspend fun saveRiderProfile(
        available: Boolean,
        vehicleLabel: String,
        phone: String,
    ): Result<Unit> {
        val uid = try {
            requireRiderUid()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "$COL_RIDER_PROFILES/$uid"
        return try {
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("available", available)
                vehicleLabel.trim().takeIf { it.isNotBlank() }?.let { put("vehicleLabel", it.take(100)) }
                phone.trim().takeIf { it.isNotBlank() }?.let { put("phone", it.take(30)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection(COL_RIDER_PROFILES).document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceOrderStage(
        order: OrderDoc,
        transition: RiderTransition,
        etaMinutes: Int = transition.defaultEtaMinutes,
    ): Result<Unit> {
        val path = "$COL_ORDERS/${order.id}"
        return try {
            val uid = requireRiderUid()
            require(RiderValidators.canRiderManageOrder(uid, order.riderId)) {
                "Not authorized to update an order assigned to another rider."
            }
            require(!RiderValidators.isTerminalOrderStatus(order.status)) {
                "This order is already completed or cancelled."
            }
            val currentStage = RiderValidators.resolveCurrentStage(order)
            require(RiderValidators.isValidStageTransition(currentStage, transition.stage)) {
                "Invalid delivery stage transition from ${currentStage.label} to ${transition.stage.label}."
            }
            val safeEta = if (transition.stage == RiderStage.DELIVERED) {
                0
            } else {
                etaMinutes.coerceIn(RiderValidators.MIN_ETA_MINUTES, RiderValidators.MAX_ETA_MINUTES)
            }
            val payload = buildMap<String, Any> {
                put("riderStage", transition.stage.wireValue)
                transition.orderStatus?.let { put("status", it) }
                transition.statusStep?.let { put("statusStep", it.coerceIn(0, 3)) }
                put("etaMinutes", safeEta)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection(COL_ORDERS).document(order.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderEta(
        order: OrderDoc,
        etaMinutes: Int,
    ): Result<Unit> {
        val path = "$COL_ORDERS/${order.id}"
        return try {
            val uid = requireRiderUid()
            require(RiderValidators.canRiderManageOrder(uid, order.riderId)) {
                "Not authorized to update ETA for this order."
            }
            require(!RiderValidators.isTerminalOrderStatus(order.status)) {
                "Cannot update ETA on a completed or cancelled order."
            }
            val safeEta = etaMinutes.coerceIn(RiderValidators.MIN_ETA_MINUTES, RiderValidators.MAX_ETA_MINUTES)
            db.collection(COL_ORDERS).document(order.id).update(
                mapOf(
                    "etaMinutes" to safeEta,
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
        const val COL_ORDERS = "orders"
        const val COL_RIDER_PROFILES = "riderProfiles"
    }
}
