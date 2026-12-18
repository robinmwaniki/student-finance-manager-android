package com.robinmwaniki.studentfinance.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(budget: LocalBudgetEntity)

    @Update
    suspend fun update(budget: LocalBudgetEntity): Int

    @Query("DELETE FROM local_budgets WHERE budgetId = :budgetId")
    suspend fun delete(budgetId: String): Int
}
