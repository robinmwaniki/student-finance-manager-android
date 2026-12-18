package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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

    @Test
    fun transactionalInsertRejectsCaseInsensitiveDuplicate() = runBlocking {
        dao.insert(budget("first", "Transport", "100.00"))

        val inserted = dao.insertIfCategoryPeriodAvailable(budget("second", " transport ", "150.00"))

        assertFalse(inserted)
        val stored = dao.observeAll().first()
        assertEquals(1, stored.size)
        assertEquals("first", stored.single().budgetId)
        assertEquals("100.00", stored.single().limitAmount)
    }

    @Test
    fun concurrentCaseVariantInsertsAllowOnlyOneBudget() = runBlocking {
        val results = coroutineScope {
            listOf(
                async { dao.insertIfCategoryPeriodAvailable(budget("first", "Transport")) },
                async { dao.insertIfCategoryPeriodAvailable(budget("second", " transport ")) }
            ).map { it.await() }
        }

        assertEquals(1, results.count { it })
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun transactionalUpdateRejectsDuplicateButAllowsCurrentRow() = runBlocking {
        val transport = budget("transport", "Transport", "100.00")
        val food = budget("food", "Food", "200.00")
        dao.insert(transport)
        dao.insert(food)

        val duplicate = dao.updateIfCategoryPeriodAvailable(
            food.copy(category = " transport ", limitAmount = "250.00")
        )
        val sameRow = dao.updateIfCategoryPeriodAvailable(
            transport.copy(limitAmount = "125.00")
        )

        assertEquals(-1, duplicate)
        assertEquals(1, sameRow)
        val stored = dao.observeAll().first().associateBy { it.budgetId }
        assertEquals("100.00", stored.getValue("food").limitAmount)
        assertEquals("125.00", stored.getValue("transport").limitAmount)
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
