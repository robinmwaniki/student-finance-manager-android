package com.robinmwaniki.studentfinance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.robinmwaniki.studentfinance.data.local.LocalTransactionEntity
import com.robinmwaniki.studentfinance.data.local.StudentFinanceDatabase
import com.robinmwaniki.studentfinance.data.local.SyncState
import com.robinmwaniki.studentfinance.domain.TransactionDraftInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.UUID

@Composable
fun LocalTransactionReviewScreen() {
    val context = LocalContext.current
    val dao = remember(context) { StudentFinanceDatabase.getInstance(context).localTransactionDao() }
    val drafts by dao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var selectedForDiscard by remember { mutableStateOf<LocalTransactionEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Transaction drafts", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Review transactions captured or entered on this device. Nothing is posted to your ledger automatically.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            statusMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }

            if (drafts.isEmpty()) {
                Text(
                    "No local transaction drafts yet. Add one or paste a supported message from Settings.",
                    style = MaterialTheme.typography.bodyLarge
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(drafts, key = { it.localId }) { draft ->
                        TransactionDraftCard(draft = draft, onDiscard = { selectedForDiscard = draft })
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        ) {
            Text("Add")
        }
    }

    if (showCreateDialog) {
        CreateTransactionDraftDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { type, amount, description ->
                val now = System.currentTimeMillis()
                val localId = UUID.randomUUID().toString()
                val draft = LocalTransactionEntity(
                    localId = localId,
                    type = type,
                    amount = amount,
                    currencyCode = "KES",
                    description = description,
                    occurredAtEpochMillis = now,
                    createdAtEpochMillis = now,
                    updatedAtEpochMillis = now,
                    idempotencyKey = UUID.randomUUID().toString(),
                    syncState = SyncState.PENDING.name
                )
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching { dao.insert(draft) }.isSuccess
                    }
                    statusMessage = if (saved) {
                        "Draft saved on this device. It has not been posted or synchronized."
                    } else {
                        "Could not save this draft. Please try again."
                    }
                    if (saved) showCreateDialog = false
                }
            }
        )
    }

    selectedForDiscard?.let { draft ->
        AlertDialog(
            onDismissRequest = { selectedForDiscard = null },
            title = { Text("Discard this draft?") },
            text = { Text("This removes the local draft from this device. It does not affect any transaction already posted to the server.") },
            confirmButton = {
                TextButton(onClick = {
                    selectedForDiscard = null
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) {
                            dao.deleteUnsubmittedDraft(draft.localId)
                        }
                        statusMessage = if (deleted == 1) {
                            "Draft discarded."
                        } else {
                            "This draft has already been submitted and cannot be discarded here."
                        }
                    }
                }) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedForDiscard = null }) {
                    Text("Keep draft")
                }
            }
        )
    }
}

@Composable
private fun CreateTransactionDraftDialog(
    onDismiss: () -> Unit,
    onSave: (type: String, amount: String, description: String) -> Unit
) {
    var type by remember { mutableStateOf("EXPENSE") }
    var amountInput by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var validationMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New transaction draft") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == "EXPENSE",
                        onClick = { type = "EXPENSE" },
                        label = { Text("Expense") }
                    )
                    FilterChip(
                        selected = type == "INCOME",
                        onClick = { type = "INCOME" },
                        label = { Text("Income") }
                    )
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it; validationMessage = null },
                    label = { Text("Amount (KES)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 120) description = it; validationMessage = null },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                validationMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Saved locally as a pending draft. You can review it before any future synchronization.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val normalizedAmount = TransactionDraftInput.normalizeAmount(amountInput)
                when {
                    normalizedAmount == null -> validationMessage = "Enter an amount greater than zero with up to two decimal places."
                    description.isBlank() -> validationMessage = "Enter a description for this transaction."
                    else -> onSave(type, normalizedAmount, description.trim())
                }
            }) {
                Text("Save draft")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TransactionDraftCard(
    draft: LocalTransactionEntity,
    onDiscard: () -> Unit
) {
    val capturedAt = remember(draft.createdAtEpochMillis) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(draft.createdAtEpochMillis))
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(draft.type.replace('_', ' '), style = MaterialTheme.typography.titleMedium)
                Text(
                    draft.amount + " " + draft.currencyCode,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(draft.description, style = MaterialTheme.typography.bodyMedium)
            Text("Captured: " + capturedAt, style = MaterialTheme.typography.bodySmall)
            Text(
                "Status: " + draft.syncState.lowercase().replace('_', ' '),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            draft.lastSyncError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (draft.syncState != "SYNCED") {
                OutlinedButton(onClick = onDiscard) {
                    Text("Discard draft")
                }
            }
        }
    }
}
