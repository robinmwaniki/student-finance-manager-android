package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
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
        if (::database.isInitialized) {
            database.close()
        }
    }

    @Test
    fun insertAndFindReturnsPersistedTransaction() = runBlocking {
        val transaction = transaction(localId = "local-1", idempotencyKey = "request-1")

        dao.insert(transaction)

        assertEquals(transaction, dao.findByLocalId("local-1"))
        assertEquals(listOf(transaction), dao.observeAll().first())
    }

    @Test
    fun duplicateIdempotencyKeyIsRejected() = runBlocking {
        dao.insert(transaction(localId = "local-1", idempotencyKey = "same-request"))

        val exception = org.junit.Assert.assertThrows(SQLiteConstraintException::class.java) {
            runBlocking {
                dao.insert(transaction(localId = "local-2", idempotencyKey = "same-request"))
            }
        }

        assertNotNull(exception)
        assertNull(dao.findByLocalId("local-2"))
    }

    @Test
    fun retryableQueryReturnsOnlyPendingAndFailedInCreationOrder() = runBlocking {
        val pending = transaction(
            localId = "pending",
            idempotencyKey = "request-pending",
            createdAt = 100L
        )
        val failed = transaction(
            localId = "failed",
            idempotencyKey = "request-failed",
            createdAt = 200L
        ).copy(syncState = SyncState.FAILED.name)
        val syncing = transaction(
            localId = "syncing",
            idempotencyKey = "request-syncing",
            createdAt = 50L
        ).copy(syncState = SyncState.SYNCING.name)
        val synced = transaction(
            localId = "synced",
            idempotencyKey = "request-synced",
            createdAt = 25L
        ).copy(syncState = SyncState.SYNCED.name)

        listOf(pending, failed, syncing, synced).forEach { dao.insert(it) }

        assertEquals(listOf(pending, failed), dao.getRetryable())
    }

    @Test
    fun syncResultPersistsServerIdentityAndClearsPreviousError() = runBlocking {
        dao.insert(
            transaction(localId = "local-1", idempotencyKey = "request-1")
                .copy(lastSyncError = "Temporary network failure")
        )

        val updatedRows = dao.updateSyncResult(
            localId = "local-1",
            state = SyncState.SYNCED.name,
            serverId = "server-42",
            error = null,
            updatedAtEpochMillis = 300L
        )

        val saved = dao.findByLocalId("local-1")
        assertEquals(1, updatedRows)
        assertNotNull(saved)
        assertEquals(SyncState.SYNCED.name, saved?.syncState)
        assertEquals("server-42", saved?.serverId)
        assertNull(saved?.lastSyncError)
        assertEquals(300L, saved?.updatedAtEpochMillis)
    }

    @Test
    fun syncResultForUnknownLocalIdUpdatesNoRows() = runBlocking {
        val updatedRows = dao.updateSyncResult(
            localId = "missing",
            state = SyncState.SYNCED.name,
            serverId = "server-42",
            error = null,
            updatedAtEpochMillis = 300L
        )

        assertEquals(0, updatedRows)
    }

    private fun transaction(
        localId: String,
        idempotencyKey: String,
        createdAt: Long = 100L
    ) = LocalTransactionEntity(
        localId = localId,
        type = "EXPENSE",
        amount = "125.50",
        currencyCode = "KES",
        description = "Transport",
        occurredAtEpochMillis = 1_800_000_000_000L,
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = createdAt,
        idempotencyKey = idempotencyKey
    )
}
