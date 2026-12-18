package com.robinmwaniki.studentfinance.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val TRANSACTIONS = "transactions"
    const val BUDGETS = "budgets"
    const val SETTINGS = "settings"
}

private data class AppTab(
    val route: String,
    val label: String,
    val marker: String
)

private val appTabs = listOf(
    AppTab(AppRoutes.DASHBOARD, "Home", "⌂"),
    AppTab(AppRoutes.TRANSACTIONS, "Transactions", "↕"),
    AppTab(AppRoutes.BUDGETS, "Budgets", "▤"),
    AppTab(AppRoutes.SETTINGS, "Settings", "⚙")
)

@Composable
fun StudentFinanceApp(
    sharedSmsText: String? = null,
    sharedSmsImportId: Long = 0L
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    LaunchedEffect(sharedSmsImportId) {
        if (!sharedSmsText.isNullOrBlank()) {
            navController.navigate(AppRoutes.SETTINGS) { launchSingleTop = true }
        }
    }

    Scaffold(
        bottomBar = {
            FinanceNavigationBar(
                currentDestination = currentDestination,
                onTabSelected = { route ->
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    ) { contentPadding ->
        NavHost(
            navController = navController,
            startDestination = if (sharedSmsText.isNullOrBlank()) AppRoutes.DASHBOARD else AppRoutes.SETTINGS,
            modifier = Modifier.padding(contentPadding)
        ) {
            composable(AppRoutes.DASHBOARD) {
                FinanceSectionScreen(
                    title = "Your finances",
                    description = "Your income, spending and financial goals will appear here."
                )
            }
            composable(AppRoutes.TRANSACTIONS) {
                LocalTransactionReviewScreen()
            }
            composable(AppRoutes.BUDGETS) {
                FinanceSectionScreen(
                    title = "Budgets",
                    description = "Track your spending limits and savings goals here."
                )
            }
            composable(AppRoutes.SETTINGS) {
                NotificationCaptureSettingsScreen(
                    initialSmsText = sharedSmsText,
                    initialSmsImportId = sharedSmsImportId
                )
            }
        }
    }
}

@Composable
private fun FinanceNavigationBar(
    currentDestination: NavDestination?,
    onTabSelected: (String) -> Unit
) {
    NavigationBar {
        appTabs.forEach { tab ->
            NavigationBarItem(
                selected = currentDestination?.route == tab.route,
                onClick = { onTabSelected(tab.route) },
                icon = { Text(tab.marker) },
                label = { Text(tab.label) }
            )
        }
    }
}

@Composable
private fun FinanceSectionScreen(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        Text(
            text = description,
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
