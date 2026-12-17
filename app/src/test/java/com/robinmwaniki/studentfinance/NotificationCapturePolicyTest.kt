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

    @Test
    fun missingOrEmptySystemPermissionListMeansAccessIsRevoked() {
        assertFalse(NotificationCapturePolicy.hasListenerAccess(null, "com.example/.Listener"))
        assertFalse(NotificationCapturePolicy.hasListenerAccess("", "com.example/.Listener"))
        assertFalse(NotificationCapturePolicy.hasListenerAccess(" ", "com.example/.Listener"))
    }

    @Test
    fun listenerAccessRequiresExactComponentMatch() {
        val expected = "com.robinmwaniki.studentfinance/.capture.FinanceNotificationListenerService"
        assertTrue(NotificationCapturePolicy.hasListenerAccess(expected, expected))
        assertTrue(
            NotificationCapturePolicy.hasListenerAccess(
                "com.other/.Listener:$expected:com.third/.Listener",
                expected
            )
        )
        assertFalse(
            NotificationCapturePolicy.hasListenerAccess(
                "com.robinmwaniki.studentfinance/.OtherListener",
                expected
            )
        )
    }
}
