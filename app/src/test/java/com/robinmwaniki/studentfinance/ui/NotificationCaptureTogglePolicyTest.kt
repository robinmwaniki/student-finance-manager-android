package com.robinmwaniki.studentfinance.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCaptureTogglePolicyTest {
    @Test
    fun enabledCaptureCanAlwaysBePausedEvenWhenAllowlistIsEmpty() {
        assertTrue(canToggleNotificationCapture(true, emptySet(), false))
    }

    @Test
    fun disabledCaptureRequiresAtLeastOneSelectedAppAndListenerAccess() {
        assertFalse(canToggleNotificationCapture(false, emptySet(), true))
        assertFalse(canToggleNotificationCapture(false, setOf("com.example.bank"), false))
        assertTrue(canToggleNotificationCapture(false, setOf("com.example.bank"), true))
    }

    @Test
    fun removingLastAllowedAppPausesCaptureUntilExplicitlyReenabled() {
        assertFalse(captureEnabledAfterAllowlistChange(true, emptySet()))
        assertFalse(captureEnabledAfterAllowlistChange(false, emptySet()))
        assertFalse(captureEnabledAfterAllowlistChange(false, setOf("com.example.bank")))
        assertTrue(captureEnabledAfterAllowlistChange(true, setOf("com.example.bank")))
    }

}