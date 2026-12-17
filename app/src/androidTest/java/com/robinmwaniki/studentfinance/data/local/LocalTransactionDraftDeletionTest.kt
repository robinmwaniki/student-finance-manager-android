package com.robinmwaniki.studentfinance.data.local

import android.content.Context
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
class LocalTransactionDraftDeletionTest {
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
    fun pendingDraftCanBeDiscarded() = runBlocking {
        dao.insert(transaction("pending", SyncState.PENDING))
        assertEquals(1, dao.deleteUnsubmittedDraft("pending"))
        assertNull(dao.findByLocalId("pending"))
    }

    @Test
    fun syncingAndSyncedTransactionsCannotBeDiscarded() = runBlocking {
        dao.insert(transaction("syncing", SyncState.SYNCING))
        dao.insert(transaction("synced", SyncState.SYNCED))
        assertEquals(0, dao.deleteUnsubmittedDraft("syncing"))
        assertEquals(0, dao.deleteUnsubmittedDraft("synced"))
        assertNotNull(dao.findByLocalId("syncing"))
        assertNotNull(dao.findByLocalId("synced"))
    }

    private fun transaction(localId: String, state: SyncState) = LocalTransactionEntity(
        localId = localId,
        type = "EXPENSE",
        amount = "125.50",
        currencyCode = "KES",
        description = "Transport",
        occurredAtEpochMillis = 1_800_000_000_000,
        createdAtEpochMillis = 100,
        updatedAtEpochMillis = 100,
        idempotencyKey = "key-$localId",
        syncState = state.name
    )
}
