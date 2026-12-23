package com.robinmwaniki.studentfinance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.robinmwaniki.studentfinance.data.local.LocalTransactionEntity
import com.robinmwaniki.studentfinance.data.local.StudentFinanceDatabase
import com.robinmwaniki.studentfinance.domain.FinanceDashboardSummary
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

@Composable
fun FinanceDashboardScreen() {
    val context = LocalContext.current
    val dao = remember(context) { StudentFinanceDatabase.getInstance(context).localTransactionDao() }
    val transactions by dao.observeAll().collectAsState(initial = emptyList())
    val summary = remember(transactions) { FinanceDashboardSummary.from(transactions) }
    val recentTransactions = remember(transactions) { transactions.take(5) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Overview", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "On this device · Local transaction records only",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Local net total", style = MaterialTheme.typography.titleMedium)
                    Text(
                        formatKes(summary.balance),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "Net of ${summary.transactionCount} local KES income and expense records, including drafts and records awaiting sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard("Income", summary.income, Modifier.weight(1f))
                SummaryCard("Expenses", summary.expenses, Modifier.weight(1f))
            }
        }
        item { Text("Recent activity", style = MaterialTheme.typography.titleLarge) }
        if (recentTransactions.isEmpty()) {
            item {
                Text(
                    "No local transactions yet. Add a transaction draft or import a supported payment message from Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(recentTransactions, key = { it.localId }) { transaction ->
                RecentTransactionRow(transaction)
            }
        }
        item {
            Text(
                "This is an on-device estimate, not your bank or server account balance. It includes local records regardless of sync state; records in other currencies are excluded from KES totals. Server-backed totals require authenticated API integration.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun SummaryCard(title: String, amount: BigDecimal, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(formatKes(amount), style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun RecentTransactionRow(transaction: LocalTransactionEntity) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(transaction.description, style = MaterialTheme.typography.titleSmall)
                Text(
                    transaction.type.lowercase().replaceFirstChar { it.uppercase() } +
                        " · " + transaction.syncState.lowercase(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                transactionAmountPrefix(transaction.type) +
                    transaction.amount + " " + transaction.currencyCode,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

internal fun transactionAmountPrefix(type: String): String = when (type) {
    "INCOME" -> "+"
    "EXPENSE" -> "−"
    else -> ""
}

private fun formatKes(amount: BigDecimal): String =
    "KES " + NumberFormat.getNumberInstance(Locale("en", "KE")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(amount)
