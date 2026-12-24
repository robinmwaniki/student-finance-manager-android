package com.robinmwaniki.studentfinance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.robinmwaniki.studentfinance.data.local.BudgetPeriod
import com.robinmwaniki.studentfinance.data.local.LocalBudgetEntity
import com.robinmwaniki.studentfinance.data.local.StudentFinanceDatabase
import com.robinmwaniki.studentfinance.domain.BudgetInput
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun LocalBudgetsScreen() {
    val context = LocalContext.current
    val database = remember(context) { StudentFinanceDatabase.getInstance(context) }
    val budgetDao = database.localBudgetDao()
    val budgets by budgetDao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var period by remember { mutableStateOf(BudgetPeriod.MONTHLY) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<LocalBudgetEntity?>(null) }
    var isSavingBudget by remember { mutableStateOf(false) }
    var isDeletingBudget by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Budgets", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Set weekly or monthly spending limits. Budgets are stored on this device; actual spending totals are not calculated yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = category,
            onValueChange = { category = it; error = null },
            enabled = !isSavingBudget && !isDeletingBudget,
            label = { Text("Category (e.g. Transport)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it; error = null },
            enabled = !isSavingBudget && !isDeletingBudget,
            label = { Text("Limit (KES)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BudgetPeriod.values().forEach { option ->
                if (period == option) {
                    Button(onClick = { period = option }, enabled = !isSavingBudget && !isDeletingBudget) { Text(option.label) }
                } else {
                    OutlinedButton(onClick = { period = option }, enabled = !isSavingBudget && !isDeletingBudget) { Text(option.label) }
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !isSavingBudget && !isDeletingBudget, onClick = {
                val input = BudgetInput(category, amount, period.name)
                val validation = input.validationError()
                if (validation != null) {
                    error = validation
                } else {
                    val now = System.currentTimeMillis()
                    val existing = budgets.firstOrNull { it.budgetId == editingId }
                    isSavingBudget = true
                    scope.launch {
                        try {
                            val normalizedCategory = category.trim().replace(Regex("\\s+"), " ")
                            val budget = LocalBudgetEntity(
                                budgetId = editingId ?: UUID.randomUUID().toString(),
                                category = normalizedCategory,
                                limitAmount = input.normalizedAmount(),
                                period = period.name,
                                createdAtEpochMillis = existing?.createdAtEpochMillis ?: now,
                                updatedAtEpochMillis = now
                            )
                            if (existing == null) {
                                val inserted = budgetDao.insertIfCategoryPeriodAvailable(budget)
                                if (!inserted) {
                                    error = "A ${period.name.lowercase()} budget for this category already exists."
                                    return@launch
                                }
                            } else {
                                when (budgetDao.updateIfCategoryPeriodAvailable(budget)) {
                                    -1 -> {
                                        error = "A ${period.name.lowercase()} budget for this category already exists."
                                        return@launch
                                    }
                                    0 -> {
                                        error = "This budget no longer exists. Refresh the list and try again."
                                        return@launch
                                    }
                                }
                            }
                            category = ""
                            amount = ""
                            period = BudgetPeriod.MONTHLY
                            editingId = null
                            error = null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: android.database.sqlite.SQLiteConstraintException) {
                            error = "A ${period.name.lowercase()} budget for this category already exists."
                        } catch (_: Exception) {
                            error = "Could not save this budget because local storage is unavailable. Please try again."
                        } finally {
                            isSavingBudget = false
                        }
                    }
                }
            }) { Text(if (isSavingBudget) "Saving..." else if (editingId == null) "Add budget" else "Save changes") }
            if (editingId != null) {
                TextButton(enabled = !isSavingBudget && !isDeletingBudget, onClick = {
                    category = ""
                    amount = ""
                    period = BudgetPeriod.MONTHLY
                    editingId = null
                    error = null
                }) { Text("Cancel") }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("Your limits", style = MaterialTheme.typography.titleLarge)
        if (budgets.isEmpty()) {
            Text("No budgets yet. Add a category limit above.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(budgets, key = { it.budgetId }) { budget ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(budget.category, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "KES ${budget.limitAmount} · ${BudgetPeriod.valueOf(budget.period).label}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(enabled = !isSavingBudget && !isDeletingBudget, onClick = {
                                    editingId = budget.budgetId
                                    category = budget.category
                                    amount = budget.limitAmount
                                    period = BudgetPeriod.valueOf(budget.period)
                                    error = null
                                }) { Text("Edit") }
                                TextButton(enabled = !isSavingBudget && !isDeletingBudget, onClick = { deleteTarget = budget }) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { budget ->
        AlertDialog(
            onDismissRequest = { if (!isDeletingBudget) deleteTarget = null },
            title = { Text("Delete budget?") },
            text = { Text("Remove the ${budget.category} budget from this device?") },
            confirmButton = {
                TextButton(enabled = !isDeletingBudget, onClick = {
                    isDeletingBudget = true
                    scope.launch {
                        try {
                            val deleted = budgetDao.delete(budget.budgetId)
                            if (deleted == 1) {
                                if (editingId == budget.budgetId) {
                                    editingId = null
                                    category = ""
                                    amount = ""
                                    period = BudgetPeriod.MONTHLY
                                }
                                deleteTarget = null
                                error = null
                            } else {
                                error = "This budget no longer exists. Refresh the list."
                                deleteTarget = null
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            error = "Could not delete this budget because local storage is unavailable. Please try again."
                        } finally {
                            isDeletingBudget = false
                        }
                    }
                }) { Text(if (isDeletingBudget) "Deleting..." else "Delete") }
            },
            dismissButton = { TextButton(enabled = !isDeletingBudget, onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}
