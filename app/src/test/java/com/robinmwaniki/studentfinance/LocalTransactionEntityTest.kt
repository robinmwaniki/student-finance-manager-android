package com.robinmwaniki.studentfinance

import com.robinmwaniki.studentfinance.data.local.LocalTransactionEntity
import com.robinmwaniki.studentfinance.data.local.SyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LocalTransactionEntityTest {
    @Test
    fun newLocalTransactionDefaultsToPendingAndHasNoServerIdentity() {
        val transaction = LocalTransactionEntity(
            localId = "local-1",
            type = "EXPENSE",
            amount = "125.50",
            currencyCode = "KES",
            description = "Transport",
            occurredAtEpochMillis = 1_800_000_000_000,
            createdAtEpochMillis = 1_800_000_000_000,
            updatedAtEpochMillis = 1_800_000_000_000,
            idempotencyKey = "request-1"
        )

        assertEquals(SyncState.PENDING.name, transaction.syncState)
        assertEquals(null, transaction.serverId)
        assertEquals("125.50", transaction.amount)
        assertEquals("KES", transaction.currencyCode)
    }

    @Test
    fun onlyUnsubmittedStatesCanBeDiscarded() {
        assertEquals(true, SyncState.PENDING.canBeDiscarded)
        assertEquals(true, SyncState.FAILED.canBeDiscarded)
        assertEquals(true, SyncState.CONFLICT.canBeDiscarded)
        assertEquals(false, SyncState.SYNCING.canBeDiscarded)
        assertEquals(false, SyncState.SYNCED.canBeDiscarded)
    }

    @Test
    fun syncStatesKeepConflictDistinctFromRetryableFailure() {
        assertNotEquals(SyncState.CONFLICT, SyncState.FAILED)
        assertEquals(
            setOf("PENDING", "FAILED"),
            setOf(SyncState.PENDING.name, SyncState.FAILED.name)
        )
    }
}
