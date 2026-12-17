package com.robinmwaniki.studentfinance.capture

import java.math.BigDecimal
import java.security.MessageDigest

/** Parses conservative transaction drafts; raw message text is never persisted. */
data class ParsedNotificationTransaction(
    val amount: String,
    val currencyCode: String,
    val type: String,
    val receiptReference: String?,
    val idempotencyKey: String,
    val occurredAtEpochMillis: Long
)

object NotificationTransactionParser {
    private val amountPattern = Regex("""(?i)(?:KSh|KES)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:KSh|KES)""")
    private val receiptPattern = Regex("""\b([A-Z0-9]{8,14})\b""", RegexOption.IGNORE_CASE)

    fun parseSms(text: String, occurredAtEpochMillis: Long): ParsedNotificationTransaction? =
        parse("manual-sms-import", text, occurredAtEpochMillis)

    /** Returns null for balance-only alerts, malformed amounts, reversals and unrelated text. */
    fun parse(packageName: String, text: String, postedAtEpochMillis: Long): ParsedNotificationTransaction? {
        val normalized = text.replace("\u00a0", " ").trim()
        if (normalized.isEmpty()) return null
        val lower = normalized.lowercase()
        if (listOf("balance", "available balance", "account balance").any { lower.contains(it) } &&
            listOf("sent", "received", "paid", "withdrawn", "debit", "credit").none { lower.contains(it) }
        ) return null
        if (listOf("reversal", "reversed", "reversal of").any { lower.contains(it) }) return null
        val match = amountPattern.find(normalized) ?: return null
        val rawAmount = (match.groups[1]?.value ?: match.groups[2]?.value)?.replace(",", "") ?: return null
        val amount = runCatching { BigDecimal(rawAmount) }.getOrNull() ?: return null
        if (amount <= BigDecimal.ZERO) return null
        val type = when {
            listOf("received", "credited", "deposit", "you have received").any { lower.contains(it) } -> "INCOME"
            listOf("sent", "paid", "withdrawn", "debited", "purchase", "payment").any { lower.contains(it) } -> "EXPENSE"
            else -> return null
        }
        val receipt = receiptPattern.findAll(normalized).map { it.groupValues[1].uppercase() }
            .firstOrNull { it.any(Char::isDigit) && it.any(Char::isLetter) }
        // Receipt keys omit the capture source so SMS and notification imports deduplicate.
        val keyMaterial = receipt?.let { "receipt:$it" }
            ?: "$packageName:${amount.stripTrailingZeros().toPlainString()}:$type:$postedAtEpochMillis"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(keyMaterial.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return ParsedNotificationTransaction(
            amount = amount.setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString(),
            currencyCode = "KES",
            type = type,
            receiptReference = receipt,
            idempotencyKey = "transaction:$digest",
            occurredAtEpochMillis = postedAtEpochMillis
        )
    }
}
