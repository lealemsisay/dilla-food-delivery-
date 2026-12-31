package com.example.data.firebase

import android.util.Log
import com.example.data.db.DeliveryOrderEntity
import com.example.data.db.FavoriteVendorEntity
import com.example.data.db.SavedAddressEntity
import com.example.data.db.SwiftDropDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SyncSnapshot(
    val status: String = SyncStatus.OFFLINE,
    val isOnline: Boolean = true,
    val lastSyncedAtMillis: Long = 0L,
    val pendingCount: Int = 0,
    val lastError: String? = null,
)

/**
 * Pure conflict-resolution rules for Room <-> Firestore sync, isolated for deterministic unit tests.
 */
object SyncConflictResolver {
    enum class Winner { LOCAL, REMOTE }

    fun resolve(
        localUpdatedAt: Long,
        localSyncStatus: String,
        remoteUpdatedAt: Long,
    ): Winner {
        // Never clobber unsynced local changes with older or equal cloud state.
        if (localSyncStatus != SyncStatus.SYNCED && localUpdatedAt >= remoteUpdatedAt) {
            return Winner.LOCAL
        }
        return if (remoteUpdatedAt >= localUpdatedAt) Winner.REMOTE else Winner.LOCAL
    }
}

class SyncManager(
    private val dao: SwiftDropDao,
    private val firestore: FirestoreDataSource,
    private val connectivityObserver: ConnectivityObserver,
) {
    private val syncMutex = Mutex()

    private val _syncState = MutableStateFlow(
        SyncSnapshot(
            status = if (connectivityObserver.isOnline.value) SyncStatus.SYNCED else SyncStatus.OFFLINE,
            isOnline = connectivityObserver.isOnline.value,
        ),
    )
    val syncState: StateFlow<SyncSnapshot> = _syncState.asStateFlow()

    fun updateOnlineStatus(online: Boolean) {
        _syncState.update {
            it.copy(
                isOnline = online,
                status = if (!online) SyncStatus.OFFLINE else if (it.pendingCount > 0) SyncStatus.PENDING else it.status,
            )
        }
    }

    suspend fun syncAll(user: AuthUser): Result<Unit> = syncMutex.withLock {
        if (!connectivityObserver.checkCurrentlyOnline()) {
            _syncState.update {
                it.copy(
                    isOnline = false,
                    status = SyncStatus.OFFLINE,
                    pendingCount = countPendingLocal(),
                )
            }
            return Result.success(Unit)
        }

        _syncState.update { it.copy(status = SyncStatus.SYNCING, isOnline = true, lastError = null) }

        return try {
            var errors = 0

            // 1. Ensure user profile doc exists (never elevates role)
            if (firestore.ensureUserProfile(user).isFailure) {
                errors++
            }

            // 2. Push unsynced local orders, addresses, favorites
            errors += pushPendingOrders(user.uid)
            errors += pushPendingAddresses(user.uid)
            errors += pushPendingFavorites(user.uid)

            // 3. Pull cloud records and merge safely into Room (never deletes valid cloud records)
            errors += pullAndMergeOrders(user.uid)
            errors += pullAndMergeAddresses(user.uid)
            errors += pullAndMergeFavorites(user.uid)

            val pending = countPendingLocal()
            if (errors == 0) {
                val now = System.currentTimeMillis()
                firestore.markUserLastSynced(user.uid)
                _syncState.update {
                    it.copy(
                        status = if (pending == 0) SyncStatus.SYNCED else SyncStatus.PENDING,
                        isOnline = true,
                        lastSyncedAtMillis = now,
                        pendingCount = pending,
                        lastError = null,
                    )
                }
                Result.success(Unit)
            } else {
                val msg = "Sync completed with $errors item(s) waiting to retry"
                _syncState.update {
                    it.copy(
                        status = SyncStatus.ERROR,
                        isOnline = true,
                        pendingCount = pending,
                        lastError = msg,
                    )
                }
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Full sync failed", e)
            _syncState.update {
                it.copy(
                    status = SyncStatus.ERROR,
                    pendingCount = countPendingLocal(),
                    lastError = e.message ?: "Sync failed",
                )
            }
            Result.failure(e)
        }
    }

    private suspend fun countPendingLocal(): Int {
        return dao.getPendingOrders().size +
            dao.getPendingAddresses().size +
            dao.getPendingFavorites().size
    }

    private suspend fun pushPendingOrders(uid: String): Int {
        var failures = 0
        for (order in dao.getPendingOrders()) {
            val res = firestore.upsertOrder(order, uid)
            res.onSuccess { remoteId ->
                dao.markOrderSync(
                    id = order.id,
                    ownerUid = uid,
                    remoteId = remoteId,
                    syncStatus = SyncStatus.SYNCED,
                    updatedAtRemote = System.currentTimeMillis(),
                )
                if (order.userRating in 1..5) {
                    firestore.upsertReview(remoteId, order.vendorId, order.userRating, uid)
                }
            }.onFailure {
                failures++
                dao.markOrderSync(
                    id = order.id,
                    ownerUid = uid,
                    remoteId = order.remoteId,
                    syncStatus = SyncStatus.ERROR,
                    updatedAtRemote = order.updatedAtRemote,
                )
            }
        }
        return failures
    }

    private suspend fun pushPendingAddresses(uid: String): Int {
        var failures = 0
        for (address in dao.getPendingAddresses()) {
            val res = firestore.upsertAddress(address, uid)
            res.onSuccess { remoteId ->
                dao.markAddressSync(
                    id = address.id,
                    ownerUid = uid,
                    remoteId = remoteId,
                    syncStatus = SyncStatus.SYNCED,
                    updatedAtRemote = System.currentTimeMillis(),
                )
            }.onFailure {
                failures++
                dao.markAddressSync(
                    id = address.id,
                    ownerUid = uid,
                    remoteId = address.remoteId,
                    syncStatus = SyncStatus.ERROR,
                    updatedAtRemote = address.updatedAtRemote,
                )
            }
        }
        return failures
    }

    private suspend fun pushPendingFavorites(uid: String): Int {
        var failures = 0
        for (fav in dao.getPendingFavorites()) {
            val res = firestore.addFavorite(fav.vendorId, uid)
            res.onSuccess { docId ->
                dao.addFavorite(
                    fav.copy(
                        ownerUid = uid,
                        remoteId = docId,
                        syncStatus = SyncStatus.SYNCED,
                    ),
                )
            }.onFailure {
                failures++
            }
        }
        return failures
    }

    private suspend fun pullAndMergeOrders(uid: String): Int {
        val remoteRes = firestore.fetchUserOrders(uid)
        val remoteOrders = remoteRes.getOrElse { return 1 }
        for (doc in remoteOrders) {
            if (doc.id.isBlank()) continue
            val existing = dao.getOrderByRemoteId(doc.id)
            if (existing == null) {
                dao.insertOrder(
                    DeliveryOrderEntity(
                        orderNumber = doc.orderNumber,
                        orderType = doc.orderType,
                        vendorId = doc.vendorId,
                        title = doc.title,
                        subtitle = doc.subtitle,
                        itemsSummary = doc.itemsSummary,
                        status = doc.status,
                        statusStep = doc.statusStep,
                        pickupLabel = doc.pickupLabel,
                        dropoffAddress = doc.dropoffAddress,
                        dropoffInstructions = doc.dropoffInstructions,
                        courierName = doc.courierName,
                        courierVehicle = doc.courierVehicle,
                        subtotalCents = doc.subtotalCents,
                        deliveryFeeCents = doc.deliveryFeeCents,
                        serviceFeeCents = doc.serviceFeeCents,
                        discountCents = doc.discountCents,
                        tipCents = doc.tipCents,
                        totalCents = doc.totalCents,
                        etaMinutes = doc.etaMinutes,
                        userRating = doc.userRating,
                        createdAt = doc.createdAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        updatedAt = doc.updatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        ownerUid = uid,
                        remoteId = doc.id,
                        syncStatus = SyncStatus.SYNCED,
                        updatedAtRemote = doc.updatedAtMillis,
                    ),
                )
            } else {
                val winner = SyncConflictResolver.resolve(
                    localUpdatedAt = existing.updatedAt,
                    localSyncStatus = existing.syncStatus,
                    remoteUpdatedAt = doc.updatedAtMillis,
                )
                if (winner == SyncConflictResolver.Winner.REMOTE) {
                    dao.updateOrder(
                        existing.copy(
                            status = doc.status,
                            statusStep = doc.statusStep,
                            etaMinutes = doc.etaMinutes,
                            userRating = doc.userRating,
                            updatedAt = doc.updatedAtMillis.takeIf { it > 0L } ?: existing.updatedAt,
                            ownerUid = uid,
                            syncStatus = SyncStatus.SYNCED,
                            updatedAtRemote = doc.updatedAtMillis,
                        ),
                    )
                }
            }
        }
        return 0
    }

    private suspend fun pullAndMergeAddresses(uid: String): Int {
        val remoteRes = firestore.fetchUserAddresses(uid)
        val remoteAddresses = remoteRes.getOrElse { return 1 }
        for (doc in remoteAddresses) {
            if (doc.id.isBlank()) continue
            val existing = dao.getAddressByRemoteId(doc.id)
            if (existing == null) {
                dao.insertAddress(
                    SavedAddressEntity(
                        label = doc.label,
                        street = doc.street,
                        instructions = doc.instructions,
                        isDefault = doc.defaultAddress,
                        updatedAt = doc.updatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        ownerUid = uid,
                        remoteId = doc.id,
                        syncStatus = SyncStatus.SYNCED,
                        updatedAtRemote = doc.updatedAtMillis,
                    ),
                )
            } else {
                val winner = SyncConflictResolver.resolve(
                    localUpdatedAt = existing.updatedAt,
                    localSyncStatus = existing.syncStatus,
                    remoteUpdatedAt = doc.updatedAtMillis,
                )
                if (winner == SyncConflictResolver.Winner.REMOTE) {
                    dao.updateAddress(
                        existing.copy(
                            label = doc.label,
                            street = doc.street,
                            instructions = doc.instructions,
                            isDefault = doc.defaultAddress,
                            updatedAt = doc.updatedAtMillis.takeIf { it > 0L } ?: existing.updatedAt,
                            ownerUid = uid,
                            syncStatus = SyncStatus.SYNCED,
                            updatedAtRemote = doc.updatedAtMillis,
                        ),
                    )
                }
            }
        }
        return 0
    }

    private suspend fun pullAndMergeFavorites(uid: String): Int {
        val remoteRes = firestore.fetchUserFavorites(uid)
        val remoteFavs = remoteRes.getOrElse { return 1 }
        for (doc in remoteFavs) {
            if (doc.vendorId.isBlank()) continue
            val existing = dao.getFavorite(doc.vendorId)
            if (existing == null) {
                dao.addFavorite(
                    FavoriteVendorEntity(
                        vendorId = doc.vendorId,
                        createdAt = doc.createdAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        ownerUid = uid,
                        remoteId = doc.id,
                        syncStatus = SyncStatus.SYNCED,
                    ),
                )
            }
        }
        return 0
    }

    suspend fun deleteRemoteAddressIfSynced(remoteId: String) {
        if (remoteId.isNotBlank() && connectivityObserver.checkCurrentlyOnline()) {
            firestore.deleteAddress(remoteId)
        }
    }

    suspend fun removeRemoteFavoriteIfOnline(vendorId: String, uid: String) {
        if (uid.isNotBlank() && connectivityObserver.checkCurrentlyOnline()) {
            firestore.removeFavorite(vendorId, uid)
        }
    }

    companion object {
        private const val TAG = "SyncManager"
    }
}
