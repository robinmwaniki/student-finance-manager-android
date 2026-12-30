package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudentFinanceDatabaseMigrationTest {
    @Test
    fun versionOneUpgradePreservesTransactionDraftsAndCreatesBudgetStorage() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "student-finance-migration-test.db"
        context.deleteDatabase(databaseName)

        val databaseFile = context.getDatabasePath(databaseName)
        databaseFile.parentFile?.mkdirs()

        val versionOne = SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
        try {
            versionOne.execSQL(
                """
                CREATE TABLE IF NOT EXISTS local_transactions (
                    localId TEXT NOT NULL,
                    serverId TEXT,
                    type TEXT NOT NULL,
                    amount TEXT NOT NULL,
                    currencyCode TEXT NOT NULL,
                    description TEXT NOT NULL,
                    occurredAtEpochMillis INTEGER NOT NULL,
                    createdAtEpochMillis INTEGER NOT NULL,
                    updatedAtEpochMillis INTEGER NOT NULL,
                    idempotencyKey TEXT NOT NULL,
                    syncState TEXT NOT NULL,
                    lastSyncError TEXT,
                    PRIMARY KEY(localId)
                )
                """.trimIndent()
            )
            versionOne.execSQL(
                "CREATE INDEX IF NOT EXISTS index_local_transactions_syncState_createdAtEpochMillis " +
                    "ON local_transactions (syncState, createdAtEpochMillis)"
            )
            versionOne.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_local_transactions_idempotencyKey " +
                    "ON local_transactions (idempotencyKey)"
            )
            versionOne.execSQL(
                "CREATE INDEX IF NOT EXISTS index_local_transactions_serverId ON local_transactions (serverId)"
            )
            versionOne.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)"
            )
            versionOne.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id, identity_hash) VALUES(42, ?)",
                arrayOf("4a619ff0d9602987738840707f635bf0")
            )
            versionOne.execSQL(
                """
                INSERT INTO local_transactions (
                    localId, serverId, type, amount, currencyCode, description,
                    occurredAtEpochMillis, createdAtEpochMillis, updatedAtEpochMillis,
                    idempotencyKey, syncState, lastSyncError
                ) VALUES (?, NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL)
                """.trimIndent(),
                arrayOf(
                    "draft-before-upgrade",
                    "EXPENSE",
                    "125.50",
                    "KES",
                    "Matatu fare",
                    1_800_000_000_000L,
                    1_800_000_000_100L,
                    1_800_000_000_100L,
                    "idempotency-before-upgrade",
                    SyncState.PENDING.name
                )
            )
            versionOne.version = 1
        } finally {
            versionOne.close()
        }

        val migrated = Room.databaseBuilder(
            context,
            StudentFinanceDatabase::class.java,
            databaseName
        ).build()

        try {
            val restoredDraft = migrated.localTransactionDao().findByLocalId("draft-before-upgrade")
            assertNotNull(restoredDraft)
            assertEquals("125.50", restoredDraft?.amount)
            assertEquals("KES", restoredDraft?.currencyCode)
            assertEquals("Matatu fare", restoredDraft?.description)
            assertEquals("idempotency-before-upgrade", restoredDraft?.idempotencyKey)
            assertEquals(SyncState.PENDING.name, restoredDraft?.syncState)

            val budget = LocalBudgetEntity(
                budgetId = "budget-after-upgrade",
                category = "Transport",
                limitAmount = "500.00",
                currencyCode = "KES",
                period = BudgetPeriod.MONTHLY.name,
                createdAtEpochMillis = 1_800_000_000_000L,
                updatedAtEpochMillis = 1_800_000_000_000L
            )
            migrated.localBudgetDao().insert(budget)
            assertEquals(budget, migrated.localBudgetDao().observeAll().first().single())
        } finally {
            migrated.close()
            context.deleteDatabase(databaseName)
        }
    }
}
