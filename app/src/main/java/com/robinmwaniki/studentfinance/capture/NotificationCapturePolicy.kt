package com.robinmwaniki.studentfinance.capture

/** Centralizes notification permission, explicit opt-in, and per-source allowlist checks. */
object NotificationCapturePolicy {
    fun shouldCapture(
        captureEnabled: Boolean,
        sourcePackage: String,
        allowedPackages: Set<String>
    ): Boolean = captureEnabled && sourcePackage in allowedPackages

    /**
     * Android stores enabled notification-listener components as a colon-separated
     * list of flattened ComponentName values. Exact matching avoids treating another
     * listener from the same package as this app's permission grant.
     */
    fun hasListenerAccess(enabledListeners: String?, expectedComponent: String): Boolean {
        if (enabledListeners.isNullOrBlank() || expectedComponent.isBlank()) return false
        return enabledListeners.split(':').any { it == expectedComponent }
    }
}
