package com.robinmwaniki.studentfinance

import com.robinmwaniki.studentfinance.capture.NotificationCapturePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCapturePolicyTest {
    @Test
    fun captureIsDisabledByDefaultEvenWhenSourceIsAllowed() {
        assertFalse(
            NotificationCapturePolicy.shouldCapture(
                captureEnabled = false,
                sourcePackage = "com.safaricom.mpesa",
                allowedPackages = setOf("com.safaricom.mpesa")
            )
        )
    }

    @Test
    fun enabledCaptureOnlyAcceptsExplicitlyAllowedSources() {
        val allowed = setOf("com.safaricom.mpesa")
        assertTrue(NotificationCapturePolicy.shouldCapture(true, "com.safaricom.mpesa", allowed))
        assertFalse(NotificationCapturePolicy.shouldCapture(true, "com.other.bank", allowed))
    }

    @Test
    fun emptyAllowlistNeverCaptures() {
        assertFalse(NotificationCapturePolicy.shouldCapture(true, "com.safaricom.mpesa", emptySet()))
    }
}
