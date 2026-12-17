package com.robinmwaniki.studentfinance.ui

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import com.robinmwaniki.studentfinance.capture.FinanceNotificationListenerService

private data class LaunchableApp(val packageName: String, val label: String)

/** Lets the user choose which installed apps may create local transaction drafts. */
@Composable
fun NotificationCaptureSettingsScreen() {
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

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Notification capture", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Choose only the apps that send your financial alerts. When enabled, Android may expose notification titles and text from those apps to this service. Parsing happens on this device; raw notification text is not saved or uploaded. Detected items remain drafts for your review."
        )
        Button(onClick = {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }) {
            Text("Open Android notification access")
        }
        Text("Allowed source apps", style = MaterialTheme.typography.titleMedium)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(apps, key = { it.packageName }) { app ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = app.packageName in selected,
                        onCheckedChange = { enabled ->
                            selected = if (enabled) selected + app.packageName else selected - app.packageName
                            preferences.edit()
                                .putStringSet(FinanceNotificationListenerService.ALLOWED_PACKAGES, selected)
                                .apply()
                        }
                    )
                }
            }
        }
    }
}
