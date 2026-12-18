package com.robinmwaniki.studentfinance.domain

import java.math.BigDecimal

data class BudgetInput(
    val category: String,
    val limitAmount: String,
    val period: String
) {
    fun validationError(): String? {
        if (category.trim().isEmpty()) return "Enter a budget category."
        if (category.trim().length > 60) return "Category must be 60 characters or fewer."
        val amount = limitAmount.trim().toBigDecimalOrNull()
            ?: return "Enter a valid budget amount."
        if (amount <= BigDecimal.ZERO) return "Budget amount must be greater than zero."
        if (amount.scale().coerceAtLeast(0) > 2) return "Use no more than two decimal places."
        if (amount.precision() > 12) return "Budget amount is too large."
        if (period !in setOf("WEEKLY", "MONTHLY")) return "Choose a valid budget period."
        return null
    }

    fun normalizedAmount(): String = BigDecimal(limitAmount.trim()).setScale(2).toPlainString()
}
