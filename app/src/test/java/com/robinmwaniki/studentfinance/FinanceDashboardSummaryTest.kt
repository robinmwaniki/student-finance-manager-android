package com.robinmwaniki.studentfinance

import com.robinmwaniki.studentfinance.data.local.LocalTransactionEntity
import com.robinmwaniki.studentfinance.domain.FinanceDashboardSummary
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceDashboardSummaryTest {
    @Test
    fun totalsIncomeExpensesAndNetBalanceWithoutFloatingPointRounding() {
        val summary = FinanceDashboardSummary.from(
            listOf(
                transaction("INCOME", "1000.10"),
                transaction("EXPENSE", "250.05"),
                transaction("EXPENSE", "49.95")
            )
        )
        assertEquals(BigDecimal("1000.10"), summary.income)
        assertEquals(BigDecimal("300.00"), summary.expenses)
        assertEquals(BigDecimal("700.10"), summary.balance)
        assertEquals(3, summary.transactionCount)
    }

    @Test
    fun includesLocalRecordsRegardlessOfSyncState() {
        val summary = FinanceDashboardSummary.from(
            listOf(
                transaction("INCOME", "100.00").copy(syncState = "PENDING"),
                transaction("INCOME", "50.00").copy(syncState = "SYNCED"),
                transaction("EXPENSE", "25.00").copy(syncState = "FAILED")
            )
        )
        assertEquals(BigDecimal("150.00"), summary.income)
        assertEquals(BigDecimal("25.00"), summary.expenses)
        assertEquals(BigDecimal("125.00"), summary.balance)
        assertEquals(3, summary.transactionCount)
    }

    @Test
    fun excludesUnsupportedCurrenciesInvalidAmountsAndUnknownTypes() {
        val summary = FinanceDashboardSummary.from(
            listOf(
                transaction("INCOME", "100.00", currency = "KES"),
                transaction("EXPENSE", "50.00", currency = "USD"),
                transaction("EXPENSE", "not-a-number"),
                transaction("TRANSFER", "20.00")
            )
        )
        assertEquals(BigDecimal("100.00"), summary.income)
        assertEquals(BigDecimal.ZERO, summary.expenses)
        assertEquals(1, summary.transactionCount)
    }

    private fun transaction(type: String, amount: String, currency: String = "KES") =
        LocalTransactionEntity(
            localId = "$" + "{type}-" + "$" + "{amount}-" + "$" + "{currency}",
            type = type,
            amount = amount,
            currencyCode = currency,
            description = "Test",
            occurredAtEpochMillis = 1L,
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L,
            idempotencyKey = "$" + "{type}-" + "$" + "{amount}-" + "$" + "{currency}"
        )
}
