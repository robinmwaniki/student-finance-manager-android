package com.robinmwaniki.studentfinance

import com.robinmwaniki.studentfinance.capture.NotificationTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NotificationTransactionParserTest {
    @Test fun receivedPayment_createsIncomeDraft() {
        val result = NotificationTransactionParser.parse("com.example.bank", "You have received KSh 1,250.00 from Jane. Ref QW12ER34", 1_700_000_000_000)
        assertEquals("1250.00", result?.amount)
        assertEquals("INCOME", result?.type)
        assertEquals("KES", result?.currencyCode)
        assertEquals("QW12ER34", result?.receiptReference)
        assertEquals("Jane", result?.counterparty)
    }

    @Test fun sentPayment_createsExpenseDraft() {
        val result = NotificationTransactionParser.parse("com.example.wallet", "You have sent KSh 250.00 to a merchant", 1_700_000_000_000)
        assertEquals("250.00", result?.amount)
        assertEquals("EXPENSE", result?.type)
        assertEquals("a merchant", result?.counterparty)
    }

    @Test fun personToPersonTransfers_areNotMisclassifiedAsIncomeOrExpense() {
        val sent = NotificationTransactionParser.parse(
            "com.safaricom.mpesa",
            "QK12AB34CD Confirmed. Ksh500.00 sent to Jane Doe 0712345678 on 17/12/26 at 3:45 PM",
            1_800_000_000_000
        )
        val received = NotificationTransactionParser.parse(
            "com.safaricom.mpesa",
            "QK12AB34CE Confirmed. You have received Ksh500.00 from John Doe 0712345678 on 17/12/26 at 3:45 PM",
            1_800_000_000_000
        )

        assertEquals("TRANSFER", sent?.type)
        assertEquals("Jane Doe", sent?.counterparty)
        assertEquals("TRANSFER", received?.type)
        assertEquals("John Doe", received?.counterparty)


        val withBalance = NotificationTransactionParser.parse(
            "com.safaricom.mpesa",
            "Confirmed. Ksh500.00 transferred to Jane Doe 0712345678. New M-PESA balance is Ksh1,000.00",
            1_800_000_000_000
        )
        assertEquals("TRANSFER", withBalance?.type)
    }

    @Test fun oversizedMessages_areRejectedBeforeParsing() {
        val oversized = "You paid KSh 45.00 at shop " +
            "x".repeat(NotificationTransactionParser.MAX_MESSAGE_LENGTH)

        assertNull(NotificationTransactionParser.parse("app", oversized, 10L))
        assertNull(NotificationTransactionParser.parseSms(oversized, 10L))
    }

    @Test fun balanceOnlyAlert_isIgnored() {
        assertNull(NotificationTransactionParser.parse("com.example.bank", "Your available balance is KSh 3,000.00", 1_700_000_000_000))
    }

    @Test fun unrelatedMalformedAndReversalMessages_areIgnored() {
        assertNull(NotificationTransactionParser.parse("app", "Hello there", 10L))
        assertNull(NotificationTransactionParser.parse("app", "You paid KSh zero", 10L))
        assertNull(NotificationTransactionParser.parse("app", "Reversal of KSh 500.00 for payment AB12CD34", 10L))
    }

    @Test fun sameReceiptProducesSameIdempotencyKeyAcrossCaptureSources() {
        val notification = NotificationTransactionParser.parse("com.example.wallet", "Received KSh 90.00 Ref AB12CD34", 10L)
        val sms = NotificationTransactionParser.parseSms("Received KSh 90.00 Ref AB12CD34", 20L)
        assertEquals(notification?.idempotencyKey, sms?.idempotencyKey)
    }

    @Test fun smsWithoutReceiptUsesStableContentKeyAcrossRetryTimes() {
        val first = NotificationTransactionParser.parseSms("You paid KSh 45.00 at shop", 10L)
        val retry = NotificationTransactionParser.parseSms("You paid KSh 45.00 at shop", 20L)
        val differentMessage = NotificationTransactionParser.parseSms("You paid KSh 46.00 at shop", 20L)
        assertEquals(first?.idempotencyKey, retry?.idempotencyKey)
        assertNotEquals(first?.idempotencyKey, differentMessage?.idempotencyKey)
    }

    @Test fun mpesaMessage_parsesCounterpartyAndTransactionDateInNairobiTime() {
        val result = NotificationTransactionParser.parse(
            "manual-sms-import",
            "QK12AB34CD Confirmed. Ksh1,000.00 sent to Jane Doe 0712345678 on 17/12/26 at 3:45 PM. New M-PESA balance is Ksh2,000.00",
            1_800_000_000_000
        )

        assertEquals("1000.00", result?.amount)
        assertEquals("TRANSFER", result?.type)
        assertEquals("Jane Doe", result?.counterparty)
        assertEquals(
            java.time.LocalDateTime.of(2026, 12, 17, 15, 45)
                .atZone(java.time.ZoneId.of("Africa/Nairobi"))
                .toInstant()
                .toEpochMilli(),
            result?.transactionDateEpochMillis
        )
        assertEquals(result?.transactionDateEpochMillis, result?.occurredAtEpochMillis)
    }

    @Test fun malformedOrMissingTransactionDate_fallsBackToCaptureTimestamp() {
        val result = NotificationTransactionParser.parse(
            "manual-sms-import",
            "You paid KSh 45.00 to a shop on 39/19/26 at 3:45 PM",
            123_456L
        )

        assertEquals(123_456L, result?.occurredAtEpochMillis)
        assertNull(result?.transactionDateEpochMillis)
    }

    @Test fun malformedThousandsSeparators_areRejectedInsteadOfPartiallyParsed() {
        listOf(
            "You paid KSh 1,23.00 at a shop",
            "You paid KSh 12,34 at a shop",
            "You paid KSh 1,,000.00 at a shop",
            "You paid 1,23.00 KES at a shop",
            "You paid 12,34 KES at a shop"
        ).forEach { message ->
            assertNull(message, NotificationTransactionParser.parse("app", message, 10L))
        }
    }

    @Test fun malformedTransactionAmount_doesNotFallBackToTrailingBalanceAmount() {
        listOf(
            "You paid KSh 1,23.00 at a shop. New M-PESA balance is KSh 500.00",
            "You paid KES 12,34 at a shop. Available balance KES 2,000.00"
        ).forEach { message ->
            assertNull(message, NotificationTransactionParser.parse("app", message, 10L))
            assertNull(message, NotificationTransactionParser.parseSms(message, 10L))
        }
    }

    @Test fun futureTransactionDate_isRejectedInsteadOfCreatingAnInvalidDraft() {
        val postedAt = java.time.LocalDateTime.of(2026, 12, 17, 15, 0)
            .atZone(java.time.ZoneId.of("Africa/Nairobi"))
            .toInstant().toEpochMilli()
        val futureTransaction = NotificationTransactionParser.parseSms(
            "QK12AB34CD Confirmed. Ksh45.00 sent to Jane on 17/12/26 at 3:45 PM",
            postedAt
        )
        assertNull(futureTransaction)
    }

    @Test fun amountsAboveBackendSupportedMaximum_areRejected() {
        assertNull(
            NotificationTransactionParser.parseSms(
                "You paid KSh 1000000000000.00 at a shop",
                1_800_000_000_000L
            )
        )
        val maximum = NotificationTransactionParser.parseSms(
            "You paid KSh 999999999999.00 at a shop",
            1_800_000_000_000L
        )
        assertEquals("999999999999.00", maximum?.amount)
    }

    @Test fun validGroupedAndUngroupedAmounts_remainSupported() {
        val grouped = NotificationTransactionParser.parse("app", "You paid KSh 1,234,567.89 at a shop", 10L)
        val ungrouped = NotificationTransactionParser.parse("app", "You paid KES 1234567.89 at a shop", 10L)
        assertEquals("1234567.89", grouped?.amount)
        assertEquals("1234567.89", ungrouped?.amount)
    }

    @Test fun impossibleCalendarDates_fallBackToCaptureTimestamp() {
        listOf("31/02/26", "29/02/2025", "31/04/2026").forEach { date ->
            val result = NotificationTransactionParser.parseSms(
                "You paid KSh 45.00 at a shop on $date at 3:45 PM", 123_456L
            )
            assertEquals(123_456L, result?.occurredAtEpochMillis)
            assertNull(result?.transactionDateEpochMillis)
        }
    }

    @Test fun validLeapDay_isAccepted() {
        val result = NotificationTransactionParser.parseSms(
            "You paid KSh 45.00 at a shop on 29/02/2024", 1_800_000_000_000L
        )
        assertEquals(java.time.LocalDate.of(2024, 2, 29).atStartOfDay(java.time.ZoneId.of("Africa/Nairobi"))
            .toInstant().toEpochMilli(), result?.transactionDateEpochMillis)
    }

}
