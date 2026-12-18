package com.robinmwaniki.studentfinance.capture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCapturePolicyTest {
    @Test
    fun captureRequiresExplicitOptIn() {
        assertFalse(
            NotificationCapturePolicy.shouldCapture(
                captureEnabled = false,
                sourcePackage = "com.example.bank",
                allowedPackages = setOf("com.example.bank")
            )
        )
    }

    @Test
    fun captureRequiresExactAllowlistedSource() {
        assertFalse(
            NotificationCapturePolicy.shouldCapture(
                captureEnabled = true,
                sourcePackage = "com.example.bank.fake",
                allowedPackages = setOf("com.example.bank")
            )
        )
    }

    @Test
    fun captureAllowsOnlyEnabledAllowlistedSource() {
        assertTrue(
            NotificationCapturePolicy.shouldCapture(
                captureEnabled = true,
                sourcePackage = "com.example.bank",
                allowedPackages = setOf("com.example.bank", "com.example.wallet")
            )
        )
    }

    @Test
    fun listenerAccessRequiresExactFlattenedComponentMatch() {
        val expected = "com.example.finance/.capture.FinanceNotificationListenerService"

        assertTrue(
            NotificationCapturePolicy.hasListenerAccess(
                "com.other/.Listener:$expected",
                expected
            )
        )
        assertFalse(
            NotificationCapturePolicy.hasListenerAccess(
                "com.example.finance/.capture.OtherListener",
                expected
            )
        )
    }

    @Test
    fun listenerAccessRejectsMissingOrBlankValues() {
        assertFalse(NotificationCapturePolicy.hasListenerAccess(null, "com.example/.Listener"))
        assertFalse(NotificationCapturePolicy.hasListenerAccess("", "com.example/.Listener"))
        assertFalse(NotificationCapturePolicy.hasListenerAccess("com.example/.Listener", " "))
    }

    @Test
    fun listenerAccessDoesNotAcceptSubstringOrPrefixMatches() {
        val expected = "com.example.finance/.capture.Listener"

        assertFalse(
            NotificationCapturePolicy.hasListenerAccess(
                "com.example.finance/.capture.ListenerExtra",
                expected
            )
        )
        assertFalse(
            NotificationCapturePolicy.hasListenerAccess(
                "prefix:com.example.finance/.capture.ListenerSuffix",
                expected
            )
        )
    }
}
