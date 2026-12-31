package com.example

import com.example.data.firebase.DataUriCodec
import com.example.data.firebase.SyncConflictResolver
import com.example.data.firebase.SyncStatus
import com.example.data.firebase.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebasePhase2UnitTest {

    @Test
    fun syncConflictResolver_preservesNewerUnsyncedLocalRecord() {
        val winner = SyncConflictResolver.resolve(
            localUpdatedAt = 2_000L,
            localSyncStatus = SyncStatus.PENDING,
            remoteUpdatedAt = 1_500L,
        )
        assertEquals(SyncConflictResolver.Winner.LOCAL, winner)
    }

    @Test
    fun syncConflictResolver_preservesEqualTimestampUnsyncedLocalRecord() {
        val winner = SyncConflictResolver.resolve(
            localUpdatedAt = 2_000L,
            localSyncStatus = SyncStatus.ERROR,
            remoteUpdatedAt = 2_000L,
        )
        assertEquals(SyncConflictResolver.Winner.LOCAL, winner)
    }

    @Test
    fun syncConflictResolver_acceptsNewerRemoteRecord() {
        val winner = SyncConflictResolver.resolve(
            localUpdatedAt = 1_500L,
            localSyncStatus = SyncStatus.PENDING,
            remoteUpdatedAt = 3_000L,
        )
        assertEquals(SyncConflictResolver.Winner.REMOTE, winner)
    }

    @Test
    fun syncConflictResolver_acceptsEqualOrNewerRemoteWhenLocalAlreadySynced() {
        val winner = SyncConflictResolver.resolve(
            localUpdatedAt = 2_000L,
            localSyncStatus = SyncStatus.SYNCED,
            remoteUpdatedAt = 2_000L,
        )
        assertEquals(SyncConflictResolver.Winner.REMOTE, winner)
    }

    @Test
    fun userRole_fromWire_defaultsUnknownToCustomer() {
        assertEquals(UserRole.CUSTOMER, UserRole.fromWire(null))
        assertEquals(UserRole.CUSTOMER, UserRole.fromWire("SUPER_ROOT"))
        assertEquals(UserRole.RESTAURANT_OWNER, UserRole.fromWire("RESTAURANT_OWNER"))
        assertEquals(UserRole.DELIVERY_RIDER, UserRole.fromWire("delivery_rider"))
        assertEquals(UserRole.ADMINISTRATOR, UserRole.fromWire("ADMINISTRATOR"))
    }

    @Test
    fun dataUriCodec_validatesJpegPrefixAndSizeLimit() {
        assertTrue(DataUriCodec.isValidJpegDataUri("data:image/jpeg;base64,/9j/4AAQ"))
        assertFalse(DataUriCodec.isValidJpegDataUri(null))
        assertFalse(DataUriCodec.isValidJpegDataUri("data:image/svg+xml;base64,PHN2Zz4="))
        assertFalse(DataUriCodec.isValidJpegDataUri("data:image/jpeg;base64,"))
        val oversized = DataUriCodec.JPEG_PREFIX + "A".repeat(DataUriCodec.MAX_DATA_URI_LEN)
        assertFalse(DataUriCodec.isValidJpegDataUri(oversized))
    }
}
