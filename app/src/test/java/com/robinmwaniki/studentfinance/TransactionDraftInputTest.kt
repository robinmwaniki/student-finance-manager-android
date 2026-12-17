package com.robinmwaniki.studentfinance

import com.robinmwaniki.studentfinance.domain.TransactionDraftInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionDraftInputTest {
    @Test
    fun normalizesWholeAndDecimalAmountsWithoutFloatingPointConversion() {
        assertEquals("125", TransactionDraftInput.normalizeAmount("125"))
        assertEquals("125.5", TransactionDraftInput.normalizeAmount("125.50"))
        assertEquals("0.01", TransactionDraftInput.normalizeAmount("0.01"))
    }

    @Test
    fun rejectsZeroNegativeAndMalformedAmounts() {
        listOf("0", "0.00", "-1", "-0.01", "1,000", "1.234", "1.", ".50", "abc", "").forEach {
            assertNull("Expected '$it' to be rejected", TransactionDraftInput.normalizeAmount(it))
        }
    }

    @Test
    fun trimsWhitespaceAndRejectsAmountsBeyondSupportedRange() {
        assertEquals("10.25", TransactionDraftInput.normalizeAmount(" 10.25 "))
        assertNull(TransactionDraftInput.normalizeAmount("1000000000"))
    }
}
