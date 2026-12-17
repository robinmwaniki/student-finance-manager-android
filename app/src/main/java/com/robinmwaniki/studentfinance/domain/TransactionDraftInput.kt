package com.robinmwaniki.studentfinance.domain

import java.math.BigDecimal

/**
 * Normalizes user-entered money without converting through binary floating point.
 * Returns null for malformed, zero, negative, or more-than-two-decimal amounts.
 */
object TransactionDraftInput {
    private val amountPattern = Regex("(?:0|[1-9][0-9]{0,8})(?:\\.[0-9]{1,2})?")

    fun normalizeAmount(raw: String): String? {
        val value = raw.trim()
        if (!amountPattern.matches(value)) return null
        val amount = runCatching { BigDecimal(value) }.getOrNull() ?: return null
        if (amount.signum() <= 0) return null
        return amount.stripTrailingZeros().toPlainString()
    }
}
