package com.robinmwaniki.studentfinance

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SharedTextIntentTest {
    @Test
    fun acceptsBoundedPlainTextShares() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "KES 250 sent to merchant")

        assertEquals("KES 250 sent to merchant", SharedTextIntentParser.extract(intent))
    }

    @Test
    fun rejectsUnsupportedActionAndMimeType() {
        val unsupportedAction = Intent(Intent.ACTION_VIEW)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "message")
        val unsupportedMime = Intent(Intent.ACTION_SEND)
            .setType("text/html")
            .putExtra(Intent.EXTRA_TEXT, "message")

        assertNull(SharedTextIntentParser.extract(unsupportedAction))
        assertNull(SharedTextIntentParser.extract(unsupportedMime))
    }

    @Test
    fun rejectsBlankAndOversizedShares() {
        val blank = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "  ")
        val oversized = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "x".repeat(8_001))

        assertNull(SharedTextIntentParser.extract(blank))
        assertNull(SharedTextIntentParser.extract(oversized))
    }

    @Test
    fun malformedExtraTypeFailsClosed() {
        val malformed = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, 42)

        assertNull(SharedTextIntentParser.extract(malformed))
    }
}
