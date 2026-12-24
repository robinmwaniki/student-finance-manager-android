package com.robinmwaniki.studentfinance.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import com.robinmwaniki.studentfinance.ui.theme.StudentFinanceTheme

class NotificationSwitchAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun masterCaptureSwitchExposesItsPurposeAndCheckedState() {
        val checked = mutableStateOf(false)
        composeRule.setContent {
            AccessibleSettingSwitch(
                accessibleLabel = "Enable notification capture",
                checked = checked.value,
                onCheckedChange = { checked.value = it }
            )
        }

        composeRule.onNodeWithContentDescription("Enable notification capture").assertIsOff()
        composeRule.onNodeWithContentDescription("Enable notification capture").performClick()
        composeRule.onNodeWithContentDescription("Enable notification capture").assertIsOn()
    }

    @Test
    fun sourceAppSwitchExposesTheAppNameAndCheckedState() {
        val checked = mutableStateOf(true)
        val label = "Allow notifications from M-Pesa (com.example.mpesa)"
        composeRule.setContent {
            AccessibleSettingSwitch(
                accessibleLabel = label,
                checked = checked.value,
                onCheckedChange = { checked.value = it }
            )
        }

        composeRule.onNodeWithContentDescription(label).assertIsOn()
        composeRule.onNodeWithContentDescription(label).performClick()
        composeRule.onNodeWithContentDescription(label).assertIsOff()
    }

    @Test
    fun allowedAppsSectionCanBeReachedByScrollingTheWholeSettingsScreen() {
        composeRule.setContent {
            StudentFinanceTheme {
                NotificationCaptureSettingsScreen()
            }
        }

        composeRule.onNodeWithText("Allowed source apps").performScrollTo()
        composeRule.onNodeWithText("Allowed source apps").assertIsDisplayed()
    }
}
