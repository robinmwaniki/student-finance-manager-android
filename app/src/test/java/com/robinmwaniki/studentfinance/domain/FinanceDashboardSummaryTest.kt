package com.robinmwaniki.studentfinance.domain

import com.robinmwaniki.studentfinance.data.local.LocalTransactionEntity
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceDashboardSummaryTest {
    @Test
    fun totalsOnlyKesIncomeAndExpensesAndExcludesTransfers() {
        val summary = FinanceDashboardSummary.from(
            listOf(
                transaction("income", "INCOME", "100.50"),
                transaction("expense", "EXPENSE", "30.25"),
                transaction("transfer", "TRANSFER", "500.00")
            )
        )

        assertEquals(BigDecimal("100.50"), summary.income)
        assertEquals(BigDecimal("30.25"), summary.expenses)
        assertEquals(BigDecimal("70.25"), summary.balance)
        assertEquals(2, summary.transactionCount)
    }

    @Test
    fun ignoresOtherCurrenciesAndMalformedOrNonPositiveAmounts() {
        val summary = FinanceDashboardSummary.from(
            listOf(
                transaction("usd", "INCOME", "100.00", currency = "USD"),
                transaction("bad", "INCOME", "not-money"),
                transaction("zero", "EXPENSE", "0"),
                transaction("negative", "EXPENSE", "-2.00")
            )
        )

        assertEquals(BigDecimal.ZERO, summary.income)
        assertEquals(BigDecimal.ZERO, summary.expenses)
        assertEquals(BigDecimal.ZERO, summary.balance)
        assertEquals(0, summary.transactionCount)
    }

    @Test
    fun emptyLocalLedgerProducesZeroTotals() {
        val summary = FinanceDashboardSummary.from(emptyList())

        assertEquals(BigDecimal.ZERO, summary.income)
        assertEquals(BigDecimal.ZERO, summary.expenses)
        assertEquals(0, summary.transactionCount)
    }

    private fun transaction(
        id: String,
        type: String,
        amount: String,
        currency: String = "KES"
    ) = LocalTransactionEntity(
        localId = id,
        type = type,
        amount = amount,
        currencyCode = currency,
        description = "Test $type",
        occurredAtEpochMillis = 1L,
        createdAtEpochMillis = 1L,
        updatedAtEpochMillis = 1L,
        idempotencyKey = "key-$id"
    )
}
