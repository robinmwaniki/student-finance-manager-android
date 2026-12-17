package com.robinmwaniki.studentfinance.capture

/** Centralizes the explicit opt-in and per-source allowlist gate. */
object NotificationCapturePolicy {
    fun shouldCapture(
        captureEnabled: Boolean,
        sourcePackage: String,
        allowedPackages: Set<String>
    ): Boolean = captureEnabled && sourcePackage in allowedPackages
}
