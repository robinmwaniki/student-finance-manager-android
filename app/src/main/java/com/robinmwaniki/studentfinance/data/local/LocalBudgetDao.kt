package com.robinmwaniki.studentfinance.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalBudgetDao {
    @Query("SELECT * FROM local_budgets ORDER BY category COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<LocalBudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(budget: LocalBudgetEntity)

    @Query("DELETE FROM local_budgets WHERE budgetId = :budgetId")
    suspend fun delete(budgetId: String): Int
}
