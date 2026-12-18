package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
        dao.save(budget("b", "Transport"))
        dao.save(budget("a", "Food"))
        assertEquals(listOf("Food", "Transport"), dao.observeAll().first().map { it.category })
    }

    @Test
    fun replacesBudgetWithSameCategoryAndPeriodAndDeletesById() = runBlocking {
        dao.save(budget("first", "Transport", "100.00"))
        dao.save(budget("replacement", "Transport", "150.00"))
        val stored = dao.observeAll().first()
        assertEquals(1, stored.size)
        assertEquals("replacement", stored.single().budgetId)
        assertEquals("150.00", stored.single().limitAmount)
        assertEquals(1, dao.delete("replacement"))
        assertTrue(dao.observeAll().first().isEmpty())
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
