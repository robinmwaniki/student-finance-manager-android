package com.robinmwaniki.studentfinance.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionAmountPrefixTest {
    @Test
    fun incomeUsesPositivePrefix() {
        assertEquals("+", transactionAmountPrefix("INCOME"))
    }

    @Test
    fun expenseUsesNegativePrefix() {
        assertEquals("−", transactionAmountPrefix("EXPENSE"))
    }

    @Test
    fun transferHasNoIncomeOrExpensePrefix() {
        assertEquals("", transactionAmountPrefix("TRANSFER"))
    }
}
