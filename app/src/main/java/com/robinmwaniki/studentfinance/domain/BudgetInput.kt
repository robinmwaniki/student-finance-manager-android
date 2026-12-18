package com.robinmwaniki.studentfinance.domain

import java.math.BigDecimal

data class BudgetInput(
    val category: String,
    val limitAmount: String,
    val period: String
) {
    private val amountPattern = Regex("[0-9]+(?:\\.[0-9]{1,2})?")

    fun validationError(): String? {
        val normalizedCategory = category.trim()
        if (normalizedCategory.isEmpty()) return "Enter a budget category."
        if (normalizedCategory.length > 60) return "Category must be 60 characters or fewer."

        val rawAmount = limitAmount.trim()
        if (!amountPattern.matches(rawAmount)) return "Enter a valid budget amount."
        val amount = rawAmount.toBigDecimalOrNull()
            ?: return "Enter a valid budget amount."
        if (amount <= BigDecimal.ZERO) return "Budget amount must be greater than zero."
        val integerDigits = rawAmount.substringBefore('.').trimStart('0').length
        if (integerDigits > 10 || amount.precision() > 12) return "Budget amount is too large."
        if (period !in setOf("WEEKLY", "MONTHLY")) return "Choose a valid budget period."
        return null
    }

    fun normalizedAmount(): String = BigDecimal(limitAmount.trim()).setScale(2).toPlainString()
}
