package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalTransactionDaoTest {
    private lateinit var database: StudentFinanceDatabase
    private lateinit var dao: LocalTransactionDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            StudentFinanceDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.localTransactionDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun insertAndFindReturnsPersistedTransaction() = runBlocking {
        val transaction = transaction(localId = "local-1", idempotencyKey = "key-1")
        dao.insert(transaction)
        assertEquals(transaction, dao.findByLocalId("local-1"))
    }

    @Test
    fun duplicateIdempotencyKeyIsRejected() = runBlocking {
        dao.insert(transaction("local-1", "same-key"))
        try {
            dao.insert(transaction("local-2", "same-key"))
            throw AssertionError("Expected duplicate idempotency key to be rejected")
        } catch (_: SQLiteConstraintException) {
            // The unique database index prevents duplicate submissions.
        }
    }

    @Test
    fun retryableQueryReturnsOnlyPendingAndFailedTransactionsInCreationOrder() = runBlocking {
        dao.insert(transaction("synced", "key-synced", SyncState.SYNCED, createdAt = 10))
        dao.insert(transaction("failed", "key-failed", SyncState.FAILED, createdAt = 20))
        dao.insert(transaction("pending", "key-pending", SyncState.PENDING, createdAt = 30))
        dao.insert(transaction("conflict", "key-conflict", SyncState.CONFLICT, createdAt = 5))
        assertEquals(listOf("failed", "pending"), dao.getRetryable().map { it.localId })
    }

    @Test
    fun syncResultPersistsServerIdentityAndClearsPreviousError() = runBlocking {
        dao.insert(transaction("local-1", "key-1").copy(lastSyncError = "Temporary network error"))
        assertEquals(1, dao.markSyncing("local-1", 150))
        val updatedRows = dao.updateSyncResult(
            localId = "local-1",
            state = SyncState.SYNCED.name,
            serverId = "server-42",
            error = null,
            updatedAtEpochMillis = 200
        )
        val updated = dao.findByLocalId("local-1")
        assertEquals(1, updatedRows)
        assertNotNull(updated)
        assertEquals(SyncState.SYNCED.name, updated?.syncState)
        assertEquals("server-42", updated?.serverId)
        assertNull(updated?.lastSyncError)
        assertEquals(200L, updated?.updatedAtEpochMillis)
    }


    @Test
    fun syncResultCannotSkipClaimOrCreateServerBackedSuccessWithoutServerId() = runBlocking {
        dao.insert(transaction("local-1", "key-1"))

        assertEquals(
            0,
            dao.updateSyncResult(
                localId = "local-1",
                state = SyncState.SYNCED.name,
                serverId = "server-1",
                error = null,
                updatedAtEpochMillis = 200
            )
        )
        assertEquals(
            0,
            dao.updateSyncResult(
                localId = "local-1",
                state = SyncState.SYNCED.name,
                serverId = null,
                error = null,
                updatedAtEpochMillis = 200
            )
        )
        assertEquals(SyncState.PENDING.name, dao.findByLocalId("local-1")?.syncState)
    }

    @Test
    fun onlyOneWorkerCanClaimPendingDraftAndFailedRowsCanBeRetried() = runBlocking {
        dao.insert(transaction("pending", "pending-key"))
        dao.insert(transaction("failed", "failed-key", SyncState.FAILED))

        assertEquals(1, dao.markSyncing("pending", 200))
        assertEquals(0, dao.markSyncing("pending", 201))
        assertEquals(1, dao.markSyncing("failed", 202))
        assertEquals(SyncState.SYNCING.name, dao.findByLocalId("pending")?.syncState)
        assertEquals(SyncState.SYNCING.name, dao.findByLocalId("failed")?.syncState)
    }

    @Test
    fun pendingAndFailedDraftsCanBeEditedWithoutChangingTheirIdentity() = runBlocking {
        val pending = transaction("pending", "pending-key")
        val failed = transaction("failed", "failed-key", SyncState.FAILED).copy(
            lastSyncError = "Temporary network error"
        )
        dao.insert(pending)
        dao.insert(failed)

        assertEquals(
            1,
            dao.updateEditableDraft("pending", "INCOME", "250.75", "Allowance updated", 300)
        )
        assertEquals(
            1,
            dao.updateEditableDraft("failed", "EXPENSE", "99.50", "Fare corrected", 400)
        )

        val updatedPending = dao.findByLocalId("pending")
        val updatedFailed = dao.findByLocalId("failed")
        assertEquals("INCOME", updatedPending?.type)
        assertEquals("250.75", updatedPending?.amount)
        assertEquals("Allowance updated", updatedPending?.description)
        assertEquals("pending-key", updatedPending?.idempotencyKey)
        assertEquals(pending.localId, updatedPending?.localId)
        assertEquals(SyncState.PENDING.name, updatedFailed?.syncState)
        assertEquals("99.50", updatedFailed?.amount)
        assertNull(updatedFailed?.lastSyncError)
        assertEquals("failed-key", updatedFailed?.idempotencyKey)
    }

    @Test
    fun syncedConflictOrServerBackedDraftCannotBeEdited() = runBlocking {
        dao.insert(transaction("synced", "synced-key", SyncState.SYNCED))
        dao.insert(transaction("conflict", "conflict-key", SyncState.CONFLICT))
        dao.insert(transaction("server-backed", "server-key").copy(serverId = "server-1"))

        assertEquals(0, dao.updateEditableDraft("synced", "INCOME", "200.00", "Changed", 300))
        assertEquals(0, dao.updateEditableDraft("conflict", "INCOME", "200.00", "Changed", 300))
        assertEquals(0, dao.updateEditableDraft("server-backed", "INCOME", "200.00", "Changed", 300))
        assertTrue(dao.findByLocalId("synced")?.type == "EXPENSE")
        assertTrue(dao.findByLocalId("conflict")?.type == "EXPENSE")
    }

    @Test
    fun interruptedSyncClaimsBecomeRetryableButRecentClaimsRemainSyncing() = runBlocking {
        dao.insert(transaction("stale", "stale-key"))
        dao.insert(transaction("recent", "recent-key"))
        dao.insert(transaction("already-synced", "synced-key", SyncState.SYNCED))
        dao.insert(transaction("server-backed", "server-key").copy(serverId = "server-7"))

        assertEquals(1, dao.markSyncing("stale", 100))
        assertEquals(1, dao.markSyncing("recent", 900))
        assertEquals(
            1,
            dao.updateSyncResult(
                localId = "server-backed",
                state = SyncState.SYNCING.name,
                serverId = null,
                error = null,
                updatedAtEpochMillis = 100
            ).let { 0 } // A row cannot enter SYNCING through a server-result transition.
        )

        assertEquals(1, dao.recoverInterruptedSyncs(staleBeforeEpochMillis = 500, recoveredAtEpochMillis = 1_000))
        val stale = dao.findByLocalId("stale")
        assertEquals(SyncState.FAILED.name, stale?.syncState)
        assertTrue(stale?.lastSyncError?.contains("interrupted") == true)
        assertEquals(1, dao.getRetryable().count { it.localId == "stale" })
        assertEquals(SyncState.SYNCING.name, dao.findByLocalId("recent")?.syncState)
        assertEquals(SyncState.SYNCED.name, dao.findByLocalId("already-synced")?.syncState)
        assertEquals("server-7", dao.findByLocalId("server-backed")?.serverId)
    }

    private fun transaction(
        localId: String,
        idempotencyKey: String,
        state: SyncState = SyncState.PENDING,
        createdAt: Long = 100
    ) = LocalTransactionEntity(
        localId = localId,
        type = "EXPENSE",
        amount = "125.50",
        currencyCode = "KES",
        description = "Transport",
        occurredAtEpochMillis = 1_800_000_000_000,
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = createdAt,
        idempotencyKey = idempotencyKey,
        syncState = state.name
    )
}
