package com.robinmwaniki.studentfinance

import com.robinmwaniki.studentfinance.ui.AppRoutes
import org.junit.Assert.assertEquals
import org.junit.Test

class AppRoutesTest {
    @Test
    fun topLevelRoutesAreStableAndUnique() {
        val routes = listOf(
            AppRoutes.DASHBOARD,
            AppRoutes.TRANSACTIONS,
            AppRoutes.BUDGETS,
            AppRoutes.SETTINGS
        )

        assertEquals(4, routes.distinct().size)
        assertEquals("dashboard", AppRoutes.DASHBOARD)
        assertEquals("transactions", AppRoutes.TRANSACTIONS)
        assertEquals("budgets", AppRoutes.BUDGETS)
        assertEquals("settings", AppRoutes.SETTINGS)
    }
}
