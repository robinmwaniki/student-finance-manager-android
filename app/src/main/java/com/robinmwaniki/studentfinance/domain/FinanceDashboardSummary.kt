package com.robinmwaniki.studentfinance.domain

import com.robinmwaniki.studentfinance.data.local.LocalTransactionEntity
import java.math.BigDecimal

/**
 * A device-local snapshot, not a server ledger balance. Only valid KES
 * INCOME/EXPENSE rows are included; other currencies and malformed rows are
 * deliberately excluded rather than combined into misleading totals.
 */
data class FinanceDashboardSummary(
    val income: BigDecimal,
    val expenses: BigDecimal,
    val transactionCount: Int
) {
    val balance: BigDecimal
        get() = income.subtract(expenses)

    companion object {
        fun from(transactions: List<LocalTransactionEntity>): FinanceDashboardSummary {
            var income = BigDecimal.ZERO
            var expenses = BigDecimal.ZERO
            var count = 0

            transactions.forEach { transaction ->
                if (transaction.currencyCode != "KES") return@forEach
                val amount = transaction.amount.toBigDecimalOrNull()
                    ?.takeIf { it > BigDecimal.ZERO } ?: return@forEach

                when (transaction.type) {
                    "INCOME" -> income = income.add(amount)
                    "EXPENSE" -> expenses = expenses.add(amount)
                    else -> return@forEach
                }
                count++
            }
            return FinanceDashboardSummary(income, expenses, count)
        }
    }
}
