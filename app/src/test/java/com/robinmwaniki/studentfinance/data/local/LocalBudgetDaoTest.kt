package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalBudgetDaoTest {
    private lateinit var database: StudentFinanceDatabase
    private lateinit var dao: LocalBudgetDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context, StudentFinanceDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.localBudgetDao()
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun savesAndObservesBudgetsInCategoryOrder() = runBlocking {
        dao.insert(budget("b", "Transport"))
        dao.insert(budget("a", "Food"))
        assertEquals(listOf("Food", "Transport"), dao.observeAll().first().map { it.category })
    }

    @Test
    fun updatesExistingBudgetAndDeletesById() = runBlocking {
        val original = budget("first", "Transport", "100.00")
        dao.insert(original)
        val updated = original.copy(limitAmount = "150.00", updatedAtEpochMillis = 200)
        assertEquals(1, dao.update(updated))
        val stored = dao.observeAll().first()
        assertEquals(1, stored.size)
        assertEquals("first", stored.single().budgetId)
        assertEquals("150.00", stored.single().limitAmount)
        assertEquals(1, dao.delete("first"))
        assertTrue(dao.observeAll().first().isEmpty())
    }

    @Test
    fun duplicateCategoryAndPeriodIsRejectedWithoutReplacingExistingBudget() = runBlocking {
        dao.insert(budget("first", "Transport", "100.00"))
        try {
            dao.insert(budget("second", "Transport", "150.00"))
            throw AssertionError("Expected duplicate category and period to be rejected")
        } catch (_: SQLiteConstraintException) {
            // The unique index rejects duplicates without deleting the existing row.
        }
        val stored = dao.observeAll().first()
        assertEquals(1, stored.size)
        assertEquals("first", stored.single().budgetId)
        assertEquals("100.00", stored.single().limitAmount)
    }

    @Test
    fun duplicateLookupIgnoresCaseAndSurroundingWhitespaceButAllowsEditingSameRow() = runBlocking {
        dao.insert(budget("first", "Transport"))
        assertTrue(
            dao.hasDuplicateCategoryAndPeriod(" transport ", "MONTHLY", "another")
        )
        assertFalse(
            dao.hasDuplicateCategoryAndPeriod("TRANSPORT", "MONTHLY", "first")
        )
        assertFalse(
            dao.hasDuplicateCategoryAndPeriod("Transport", "WEEKLY", "another")
        )
    }

    private fun budget(id: String, category: String, amount: String = "100.00") =
        LocalBudgetEntity(
            budgetId = id,
            category = category,
            limitAmount = amount,
            period = BudgetPeriod.MONTHLY.name,
            createdAtEpochMillis = 1_800_000_000_000,
            updatedAtEpochMillis = 1_800_000_000_000
        )
}
