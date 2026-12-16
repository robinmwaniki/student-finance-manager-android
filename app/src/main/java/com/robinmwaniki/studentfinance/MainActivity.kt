package com.robinmwaniki.studentfinance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.robinmwaniki.studentfinance.ui.StudentFinanceApp
import com.robinmwaniki.studentfinance.ui.theme.StudentFinanceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StudentFinanceTheme {
                StudentFinanceApp()
            }
        }
    }
}
