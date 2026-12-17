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

    @Test fun smsWithoutReceiptUsesStableTimestampAndManualSource() {
        val first = NotificationTransactionParser.parseSms("You paid KSh 45.00 at shop", 10L)
        val retry = NotificationTransactionParser.parseSms("You paid KSh 45.00 at shop", 10L)
        val otherTime = NotificationTransactionParser.parseSms("You paid KSh 45.00 at shop", 20L)
        assertEquals(first?.idempotencyKey, retry?.idempotencyKey)
        assertNotEquals(first?.idempotencyKey, otherTime?.idempotencyKey)
    }
}
