package com.robinmwaniki.studentfinance

import com.robinmwaniki.studentfinance.capture.NotificationTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * Contract vectors for M-PESA SMS parsing. Keep this fixture aligned with
 * tests/Fixtures/Mpesa on the Laravel repository when either parser changes.
 */
class MpesaParserFixtureTest {
    @Test
    fun sharedMpesaVectors_matchExpectedClassificationAndNormalizedFields() {
        val stream = javaClass.classLoader?.getResourceAsStream("mpesa_parser_cases.tsv")
        assertNotNull("M-PESA parser fixture resource must be packaged in unit tests", stream)

        val postedAt = LocalDate.of(2026, 12, 27)
            .atTime(23, 59)
            .atZone(ZoneId.of("Africa/Nairobi"))
            .toInstant()
            .toEpochMilli()

        stream!!.bufferedReader().useLines { lines ->
            val cases = lines.filter { it.isNotBlank() && !it.startsWith("#") }.toList()
            assertEquals("Fixture should exercise the expected contract cases", 9, cases.size)

            cases.forEachIndexed { index, line ->
                val fields = line.split('\t', limit = 4)
                assertEquals("Fixture row ${index + 1} must have four columns", 4, fields.size)
                val (expectedType, expectedAmount, expectedCounterparty, message) = fields
                val parsed = NotificationTransactionParser.parseSms(message, postedAt)

                if (expectedType == "-") {
                    assertNull("Fixture row ${index + 1}: $message", parsed)
                } else {
                    assertNotNull("Fixture row ${index + 1}: $message", parsed)
                    assertEquals("Fixture row ${index + 1} type", expectedType, parsed?.type)
                    assertEquals("Fixture row ${index + 1} amount", expectedAmount, parsed?.amount)
                    assertEquals(
                        "Fixture row ${index + 1} counterparty",
                        expectedCounterparty.takeUnless { it == "-" },
                        parsed?.counterparty
                    )
                }
            }
        }
    }
}
