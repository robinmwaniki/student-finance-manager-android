package com.robinmwaniki.studentfinance.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceThemeTest {
    @Test
    fun selectsLightSchemeWhenDarkThemeIsDisabled() {
        assertTrue(financeColorScheme(darkTheme = false).isLight)
    }

    @Test
    fun selectsDarkSchemeWhenDarkThemeIsEnabled() {
        assertFalse(financeColorScheme(darkTheme = true).isLight)
    }
}
