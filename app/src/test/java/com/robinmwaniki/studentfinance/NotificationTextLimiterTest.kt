package com.robinmwaniki.studentfinance

import com.robinmwaniki.studentfinance.capture.NotificationTextLimiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationTextLimiterTest {
    @Test
    fun combinesTitleBodyLinesAndBigTextInOrder() {
        val result = NotificationTextLimiter.combine(
            title = "Payment",
            body = "You paid KES 50",
            lines = arrayOf("to a shop", "Ref AB12CD34"),
            bigText = "Thank you"
        )

        assertEquals("Payment You paid KES 50 to a shop Ref AB12CD34 Thank you", result)
    }

    @Test
    fun ignoresEmptyNotificationPayload() {
        assertNull(NotificationTextLimiter.combine(null, " ", emptyArray(), null))
    }

    @Test
    fun rejectsPayloadsThatWouldExceedTheParsingLimit() {
        val title = "t".repeat(NotificationTextLimiter.MAX_NOTIFICATION_TEXT_LENGTH - 1)

        assertNull(
            NotificationTextLimiter.combine(
                title = title,
                body = "x",
                lines = null,
                bigText = null
            )
        )
    }

    @Test
    fun rejectsOversizedPartBeforeConvertingItToAString() {
        val oversized = object : CharSequence {
            override val length = NotificationTextLimiter.MAX_NOTIFICATION_TEXT_LENGTH + 1
            override fun get(index: Int): Char = 'x'
            override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = error("not expected")
            override fun toString(): String = error("must not materialize oversized payload")
        }

        assertNull(NotificationTextLimiter.combine(null, oversized, null, null))
    }
}
