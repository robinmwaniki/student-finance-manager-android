package com.robinmwaniki.studentfinance.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.database.sqlite.SQLiteConstraintException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import com.robinmwaniki.studentfinance.capture.FinanceNotificationListenerService
import com.robinmwaniki.studentfinance.capture.NotificationCapturePolicy
import com.robinmwaniki.studentfinance.capture.NotificationTransactionParser
import com.robinmwaniki.studentfinance.data.local.LocalTransactionEntity
import com.robinmwaniki.studentfinance.data.local.StudentFinanceDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private data class LaunchableApp(val packageName: String, val label: String)

/** Notification preferences and permission-free, user-initiated SMS text import. */
@Composable
fun NotificationCaptureSettingsScreen(
    initialSmsText: String? = null,
    initialSmsImportId: Long = 0L,
    onSharedSmsConsumed: (Long) -> Unit = {}
) {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences(FinanceNotificationListenerService.PREFERENCES, 0)
    }
    val apps = remember(context) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map(ResolveInfo::activityInfo)
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map {
                val label = runCatching {
                    context.packageManager.getApplicationLabel(it.applicationInfo).toString()
                }.getOrDefault(it.packageName)
                LaunchableApp(it.packageName, label)
            }
            .sortedBy { it.label.lowercase() }
    }
    var selected by remember {
        mutableStateOf(preferences.getStringSet(FinanceNotificationListenerService.ALLOWED_PACKAGES, emptySet()).orEmpty().toSet())
    }
    var captureEnabled by remember {
        mutableStateOf(preferences.getBoolean(FinanceNotificationListenerService.CAPTURE_ENABLED, false))
    }
    var notificationAccessEnabled by remember(context) {
        mutableStateOf(hasNotificationListenerAccess(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val hasAccess = hasNotificationListenerAccess(context)
                notificationAccessEnabled = hasAccess
                if (!hasAccess && captureEnabled) {
                    captureEnabled = false
                    preferences.edit()
                        .putBoolean(FinanceNotificationListenerService.CAPTURE_ENABLED, false)
                        .apply()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var smsText by remember(initialSmsImportId) { mutableStateOf(initialSmsText.orEmpty()) }
    var importStatus by remember(initialSmsImportId) { mutableStateOf<String?>(null) }
    var isImportingSms by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Notification capture", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Choose only the apps that send your financial alerts. When enabled, Android may expose notification titles and text from those apps to this service. Parsing happens on this device; raw notification text is not saved or uploaded. Detected items remain drafts for your review."
        )
        Text(
            if (notificationAccessEnabled) {
                "Android notification access is enabled."
            } else {
                "Android notification access is not enabled. Capture stays paused until you enable it in Android Settings."
            },
            color = if (notificationAccessEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Enable notification capture", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Capture is off until you turn it on here. You can pause it at any time without removing Android notification access.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            AccessibleSettingSwitch(
                accessibleLabel = "Enable notification capture",
                checked = captureEnabled,
                enabled = canToggleNotificationCapture(captureEnabled, selected, notificationAccessEnabled),
                onCheckedChange = { enabled ->
                    captureEnabled = enabled
                    preferences.edit()
                        .putBoolean(FinanceNotificationListenerService.CAPTURE_ENABLED, enabled)
                        .apply()
                }
            )
        }
        Button(onClick = {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }) {
            Text(if (notificationAccessEnabled) "Manage Android notification access" else "Enable Android notification access")
        }
        Text("Import an SMS manually", style = MaterialTheme.typography.titleMedium)
        Text(
            "Paste one M-Pesa or bank transaction message. It is parsed on this device and saved as a reviewable draft. No SMS inbox permission is requested and the pasted message is not stored."
        )
        OutlinedTextField(
            value = smsText,
            enabled = !isImportingSms,
            onValueChange = {
                if (it.length <= NotificationTransactionParser.MAX_MESSAGE_LENGTH) {
                    smsText = it
                    importStatus = null
                } else {
                    smsText = ""
                    importStatus = "Message is too long to import. Paste a message of 8,000 characters or fewer."
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Paste transaction SMS") },
            minLines = 3,
            maxLines = 5
        )
        Button(
            enabled = smsText.isNotBlank() && !isImportingSms,
            onClick = {
                val parsed = NotificationTransactionParser.parseSms(smsText, System.currentTimeMillis())
                if (parsed == null) {
                    importStatus = "Not recognized. Balance alerts, reversals and unrelated messages are not imported."
                } else {
                    isImportingSms = true
                    scope.launch {
                        try {
                        val now = System.currentTimeMillis()
                        val draft = LocalTransactionEntity(
                            localId = UUID.randomUUID().toString(),
                            type = parsed.type,
                            amount = parsed.amount,
                            currencyCode = parsed.currencyCode,
                            description = buildString {
                                append("Manually imported SMS")
                                parsed.counterparty?.let { append(" · ").append(it) }
                                parsed.receiptReference?.let { append(" · Ref ").append(it) }
                            },
                            occurredAtEpochMillis = parsed.occurredAtEpochMillis,
                            createdAtEpochMillis = now,
                            updatedAtEpochMillis = now,
                            idempotencyKey = parsed.idempotencyKey
                        )
                        importStatus = try {
                            withContext(Dispatchers.IO) {
                                StudentFinanceDatabase.getInstance(context).localTransactionDao().insert(draft)
                            }
                            smsText = ""
                            onSharedSmsConsumed(initialSmsImportId)
                            "Draft saved. Review it before syncing or posting."
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: SQLiteConstraintException) {
                            // A duplicate is already safely represented by an existing draft;
                            // consume the incoming share so it is not re-presented on navigation.
                            smsText = ""
                            onSharedSmsConsumed(initialSmsImportId)
                            "This transaction was already imported."
                        } catch (_: Exception) {
                            "The draft could not be saved. Please try again."
                        }
                        } finally {
                            isImportingSms = false
                        }
                    }
                }
            }
        ) {
            Text(if (isImportingSms) "Saving..." else "Create transaction draft")
        }
        importStatus?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }

        Text("Allowed source apps", style = MaterialTheme.typography.titleMedium)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(apps, key = { it.packageName }) { app ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                    }
                    AccessibleSettingSwitch(
                        accessibleLabel = "Allow notifications from ${app.label} (${app.packageName})",
                        checked = app.packageName in selected,
                        onCheckedChange = { enabled ->
                            val updatedSelection = if (enabled) {
                                selected + app.packageName
                            } else {
                                selected - app.packageName
                            }
                            selected = updatedSelection
                            captureEnabled = captureEnabledAfterAllowlistChange(
                                captureEnabled,
                                updatedSelection
                            )
                            preferences.edit()
                                .putStringSet(FinanceNotificationListenerService.ALLOWED_PACKAGES, updatedSelection)
                                .putBoolean(FinanceNotificationListenerService.CAPTURE_ENABLED, captureEnabled)
                                .apply()
                        }
                    )
                }
            }
        }
    }
}


private fun hasNotificationListenerAccess(context: Context): Boolean {
    val enabledListeners = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    val expected = ComponentName(context, FinanceNotificationListenerService::class.java)
    return NotificationCapturePolicy.hasListenerAccess(enabledListeners, expected.flattenToString())
}


internal fun canToggleNotificationCapture(
    captureEnabled: Boolean,
    selectedPackages: Set<String>,
    notificationAccessEnabled: Boolean
): Boolean = captureEnabled || (selectedPackages.isNotEmpty() && notificationAccessEnabled)

internal fun captureEnabledAfterAllowlistChange(
    captureEnabled: Boolean,
    selectedPackages: Set<String>
): Boolean = captureEnabled && selectedPackages.isNotEmpty()


/** A switch with an explicit accessible name for screen-reader users. */
@Composable
internal fun AccessibleSettingSwitch(
    accessibleLabel: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Switch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.semantics { contentDescription = accessibleLabel }
    )
}
