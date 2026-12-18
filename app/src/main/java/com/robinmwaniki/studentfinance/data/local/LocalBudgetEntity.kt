package com.robinmwaniki.studentfinance.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A device-local spending limit. It is not a server ledger or actual spend total. */
@Entity(
    tableName = "local_budgets",
    indices = [Index(value = ["category", "period"], unique = true)]
)
data class LocalBudgetEntity(
    @PrimaryKey val budgetId: String,
    val category: String,
    /** Decimal string; never use floating-point for currency. */
    val limitAmount: String,
    val currencyCode: String = "KES",
    val period: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

enum class BudgetPeriod(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}
