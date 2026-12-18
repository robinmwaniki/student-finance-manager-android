package com.robinmwaniki.studentfinance

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.robinmwaniki.studentfinance.ui.StudentFinanceApp
import com.robinmwaniki.studentfinance.ui.theme.StudentFinanceTheme

class MainActivity : ComponentActivity() {
    private var sharedSmsText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedSmsText = extractSharedText(intent)
        renderContent()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedSmsText = extractSharedText(intent)
    }

    private fun renderContent() {
        setContent {
            StudentFinanceTheme {
                StudentFinanceApp(sharedSmsText = sharedSmsText)
            }
        }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return null
        return intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            ?.toString()
            ?.takeIf { it.isNotBlank() }
            ?.take(MAX_SHARED_TEXT_LENGTH)
    }

    companion object {
        private const val MAX_SHARED_TEXT_LENGTH = 8_000
    }
}
