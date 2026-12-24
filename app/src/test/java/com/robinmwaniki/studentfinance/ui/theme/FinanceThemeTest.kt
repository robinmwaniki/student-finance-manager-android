package com.robinmwaniki.studentfinance.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceThemeTest {
    @Test
    fun selectsLightSchemeWhenDarkThemeIsDisabled() {
        assertEquals(
            lightColorScheme().background,
            financeColorScheme(darkTheme = false).background
        )
    }

    @Test
    fun selectsDarkSchemeWhenDarkThemeIsEnabled() {
        assertEquals(
            darkColorScheme().background,
            financeColorScheme(darkTheme = true).background
        )
    }
}
