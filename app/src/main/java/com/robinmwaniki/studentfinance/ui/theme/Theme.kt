package com.robinmwaniki.studentfinance.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val FinanceLightColors = lightColorScheme()

@Composable
fun StudentFinanceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FinanceLightColors,
        content = content
    )
}
