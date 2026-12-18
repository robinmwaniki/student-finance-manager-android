package com.robinmwaniki.studentfinance.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalBudgetDao {
    @Query("SELECT * FROM local_budgets ORDER BY category COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<LocalBudgetEntity>>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM local_budgets
            WHERE lower(trim(category)) = lower(trim(:category))
              AND period = :period
              AND budgetId != :excludingBudgetId
        )
        """
    )
    suspend fun hasDuplicateCategoryAndPeriod(
        category: String,
        period: String,
        excludingBudgetId: String
    ): Boolean

    /** Checks and inserts within one Room transaction. */
    @Transaction
    suspend fun insertIfCategoryPeriodAvailable(budget: LocalBudgetEntity): Boolean {
        if (hasDuplicateCategoryAndPeriod(budget.category, budget.period, "")) return false
        insert(budget)
        return true
    }

    /** Returns -1 for a duplicate, 0 for a stale row, and 1 when updated. */
    @Transaction
    suspend fun updateIfCategoryPeriodAvailable(budget: LocalBudgetEntity): Int {
        if (hasDuplicateCategoryAndPeriod(budget.category, budget.period, budget.budgetId)) {
            return -1
        }
        return update(budget)
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(budget: LocalBudgetEntity)

    @Update
    suspend fun update(budget: LocalBudgetEntity): Int

    @Query("DELETE FROM local_budgets WHERE budgetId = :budgetId")
    suspend fun delete(budgetId: String): Int
}
