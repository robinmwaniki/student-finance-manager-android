package com.robinmwaniki.studentfinance.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BudgetInputTest {
    @Test
    fun acceptsPositiveKesAmountAndNormalizesScale() {
        val input = BudgetInput("Transport", "125", "WEEKLY")
        assertNull(input.validationError())
        assertEquals("125.00", input.normalizedAmount())
    }

    @Test
    fun rejectsZeroNegativeMalformedAndExcessPrecision() {
        listOf("0", "-1.00", "abc", "10.999").forEach { amount ->
            assertNotNull(BudgetInput("Food", amount, "MONTHLY").validationError())
        }
    }

    @Test
    fun rejectsNonDecimalNotationAndUnsupportedSeparators() {
        listOf("1e3", "+100", "1,000", "100.", ".50").forEach { amount ->
            assertNotNull(BudgetInput("Food", amount, "MONTHLY").validationError())
        }
    }

    @Test
    fun rejectsAmountsBeyondSupportedWholeNumberRange() {
        assertEquals(
            "Budget amount is too large.",
            BudgetInput("Food", "10000000000", "MONTHLY").validationError()
        )
    }

    @Test
    fun rejectsBlankCategoryAndUnsupportedPeriod() {
        assertEquals(
            "Enter a budget category.",
            BudgetInput(" ", "100", "MONTHLY").validationError()
        )
        assertEquals(
            "Choose a valid budget period.",
            BudgetInput("Food", "100", "YEARLY").validationError()
        )
    }
}
