package com.robinmwaniki.studentfinance.capture

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.robinmwaniki.studentfinance.data.local.LocalTransactionEntity
import com.robinmwaniki.studentfinance.data.local.StudentFinanceDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID

/** Saves drafts from explicitly allowlisted apps; never submits them to the server. */
class FinanceNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        val captureEnabled = preferences.getBoolean(CAPTURE_ENABLED, false)
        val allowed = preferences.getStringSet(ALLOWED_PACKAGES, emptySet()).orEmpty()
        if (!NotificationCapturePolicy.shouldCapture(captureEnabled, sbn.packageName, allowed)) return
        val extras = sbn.notification?.extras ?: return
        val text = buildString {
            append(extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty())
            append(' ')
            append(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty())
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { append(' '); append(it) }
            append(' ')
            append(extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty())
        }.trim()
        if (text.isBlank()) return
        val parsed = NotificationTransactionParser.parse(sbn.packageName, text, sbn.postTime) ?: return
        serviceScope.launch {
            val currentPreferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            val stillAllowed = currentPreferences.getBoolean(CAPTURE_ENABLED, false) &&
                sbn.packageName in currentPreferences.getStringSet(ALLOWED_PACKAGES, emptySet()).orEmpty()
            if (!stillAllowed) return@launch

            val now = System.currentTimeMillis()
            val draft = LocalTransactionEntity(
                localId = UUID.randomUUID().toString(),
                type = parsed.type,
                amount = parsed.amount,
                currencyCode = parsed.currencyCode,
                description = buildString {
                    append("Notification draft (${sbn.packageName})")
                    parsed.counterparty?.let { append(" · ").append(it) }
                    parsed.receiptReference?.let { append(" · Ref ").append(it) }
                },
                occurredAtEpochMillis = parsed.occurredAtEpochMillis,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now,
                idempotencyKey = parsed.idempotencyKey
            )
            try {
                StudentFinanceDatabase.getInstance(applicationContext).localTransactionDao().insert(draft)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Never log notification text, parsed fields, or exception details.
                Log.w(TAG, "Could not save a notification-derived transaction draft")
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "FinanceNotification"
        const val PREFERENCES = "notification_capture"
        const val ALLOWED_PACKAGES = "allowed_source_packages"
        const val CAPTURE_ENABLED = "capture_enabled"
    }
}
