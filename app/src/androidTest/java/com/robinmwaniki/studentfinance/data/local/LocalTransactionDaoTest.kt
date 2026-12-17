package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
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
        dao.insert(transaction(localId = "local-1", idempotencyKey = "same-key"))

        try {
            dao.insert(transaction(localId = "local-2", idempotencyKey = "same-key"))
            throw AssertionError("Expected duplicate idempotency key to be rejected")
        } catch (_: SQLiteConstraintException) {
            // The unique database index protects against duplicate submissions.
        }
    }

    @Test
    fun retryableQueryReturnsOnlyPendingAndFailedTransactionsInCreationOrder() = runBlocking {
        dao.insert(transaction("synced", "key-synced", SyncState.SYNCED, createdAt = 10))
        dao.insert(transaction("failed", "key-failed", SyncState.FAILED, createdAt = 20))
        dao.insert(transaction("pending", "key-pending", SyncState.PENDING, createdAt = 30))
        dao.insert(transaction("conflict", "key-conflict", SyncState.CONFLICT, createdAt = 5))

        assertEquals(
            listOf("failed", "pending"),
            dao.getRetryable().map { it.localId }
        )
    }

    @Test
    fun syncResultPersistsServerIdentityAndClearsPreviousError() = runBlocking {
        dao.insert(
            transaction("local-1", "key-1").copy(lastSyncError = "Temporary network error")
        )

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
