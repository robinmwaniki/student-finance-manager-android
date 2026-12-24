package com.robinmwaniki.studentfinance.capture

import java.math.BigDecimal
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.time.temporal.ChronoField
import java.util.Locale

/** Parses conservative transaction drafts; raw message text is never persisted. */
data class ParsedNotificationTransaction(
    val amount: String,
    val currencyCode: String,
    val type: String,
    val receiptReference: String?,
    val counterparty: String?,
    val idempotencyKey: String,
    val occurredAtEpochMillis: Long,
    val transactionDateEpochMillis: Long?
)

object NotificationTransactionParser {
    const val MAX_MESSAGE_LENGTH = 8_000
    private val maximumAmount = BigDecimal("999999999999.00")
    private val amountPattern = Regex("""(?i)(?:KSh|KES)\s*(?<![0-9,.])((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.[0-9]{1,2})?)(?![0-9,.])|(?<![0-9,.])((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.[0-9]{1,2})?)\s*(?:KSh|KES)\b""")
    private val receiptPattern = Regex("""\b([A-Z0-9]{8,14})\b""", RegexOption.IGNORE_CASE)
    private val counterpartyPattern = Regex(
        """(?i)\b(?:received from|credited by|deposit from|sent to|paid to|payment to|purchase at|paid at|from|to|at)\s+(.+?)(?=\s+(?:\+?\d{7,15}\b|on\s+\d{1,2}/\d{1,2}/\d{2,4}\b|ref(?:erence)?\b|new\s+(?:m-pesa\s+)?balance\b|balance\b)|[.,;]|$)"""
    )
    private val transactionDatePattern = Regex(
        """(?i)\bon\s+(\d{1,2}/\d{1,2}/\d{2,4})(?:\s+at\s+(\d{1,2}:\d{2}\s*(?:AM|PM)))?"""
    )
    private val personToPersonTransferPattern = Regex(
        """(?i)\b(?:sent to|received\b.*\bfrom|transferred to|transferred from|transfer(?:red)? to|transfer(?:red)? from)\b.*\b\+?\d{7,15}\b"""
    )
    private val transferKeywordPattern = Regex(
        """(?i)\b(?:transfer(?:red)?\s+(?:to|from)|send money|sent money)\b"""
    )
    private val shortDateFormatter = DateTimeFormatterBuilder()
        .appendPattern("d/M/")
        .appendValueReduced(ChronoField.YEAR, 2, 2, 2000)
        .toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ENGLISH)
        .withResolverStyle(ResolverStyle.STRICT)
    private val nairobi = ZoneId.of("Africa/Nairobi")

    fun parseSms(text: String, occurredAtEpochMillis: Long): ParsedNotificationTransaction? =
        parse("manual-sms-import", text, occurredAtEpochMillis)

    /** Returns null for balance-only alerts, malformed amounts, reversals and unrelated text. */
    fun parse(packageName: String, text: String, postedAtEpochMillis: Long): ParsedNotificationTransaction? {
        if (text.length > MAX_MESSAGE_LENGTH) return null
        val normalized = text.replace("\u00a0", " ").trim()
        if (normalized.isEmpty()) return null
        val lower = normalized.lowercase()
        if (listOf("balance", "available balance", "account balance").any { lower.contains(it) } &&
            listOf("sent", "received", "paid", "withdrawn", "debit", "credit", "transferred", "transfer", "sent money", "send money").none { lower.contains(it) }
        ) return null
        if (listOf("reversal", "reversed", "reversal of").any { lower.contains(it) }) return null
        // A malformed transaction amount must not fall through to a valid balance amount later in the same alert.
        // M-Pesa and bank notifications commonly append the new balance after the transaction details.
        val balanceMarker = Regex("""(?i)\b(?:new\s+(?:m-pesa\s+)?balance|available balance|account balance|balance)\b""")
            .find(normalized)
        val match = amountPattern.find(normalized)
            ?.takeIf { balanceMarker == null || it.range.first < balanceMarker.range.first }
            ?: return null
        val rawAmount = (match.groups[1]?.value ?: match.groups[2]?.value)?.replace(",", "") ?: return null
        val amount = runCatching { BigDecimal(rawAmount) }.getOrNull() ?: return null
        if (amount <= BigDecimal.ZERO || amount > maximumAmount) return null
        // Person-to-person movements are not income or consumption. Keep them
        // as transfer drafts so they cannot distort income/expense summaries.
        val type = when {
            transferKeywordPattern.containsMatchIn(normalized) ||
                personToPersonTransferPattern.containsMatchIn(normalized) -> "TRANSFER"
            listOf("received", "credited", "deposit", "you have received").any { lower.contains(it) } -> "INCOME"
            listOf("sent", "paid", "withdrawn", "debited", "purchase", "payment").any { lower.contains(it) } -> "EXPENSE"
            else -> return null
        }
        val receipt = receiptPattern.findAll(normalized).map { it.groupValues[1].uppercase() }
            .firstOrNull { it.any(Char::isDigit) && it.any(Char::isLetter) }
        val counterparty = counterpartyPattern.find(normalized)?.groupValues?.get(1)
            ?.trim()
            ?.trimEnd('.', ',', ';')
            ?.takeIf { it.isNotBlank() }
        val transactionDate = parseTransactionDate(normalized)
        // Match the backend import rule: a transaction date cannot be in the future.
        if (transactionDate != null && transactionDate > postedAtEpochMillis) return null
        // Receipt keys omit the capture source so SMS and notification imports deduplicate.
        val keyMaterial = receipt?.let { "receipt:$it" }
            ?: if (packageName == "manual-sms-import") {
                // A repeated manual import of the same message should remain a duplicate
                // even when the user retries it later. Persist only the digest, never text.
                "manual:$normalized"
            } else {
                "$packageName:${amount.stripTrailingZeros().toPlainString()}:$type:$postedAtEpochMillis"
            }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(keyMaterial.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return ParsedNotificationTransaction(
            amount = amount.setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString(),
            currencyCode = "KES",
            type = type,
            receiptReference = receipt,
            counterparty = counterparty,
            idempotencyKey = "transaction:$digest",
            occurredAtEpochMillis = transactionDate ?: postedAtEpochMillis,
            transactionDateEpochMillis = transactionDate
        )
    }

    private fun parseTransactionDate(message: String): Long? {
        val match = transactionDatePattern.find(message) ?: return null
        val dateText = match.groupValues[1]
        val timeText = match.groupValues[2]
        return runCatching {
            val date = if (dateText.substringAfterLast('/').length == 2) {
                LocalDate.parse(dateText, shortDateFormatter)
            } else {
                LocalDate.parse(dateText, fullDateFormatter)
            }
            val time = if (timeText.isBlank()) LocalTime.MIDNIGHT
            else LocalTime.parse(timeText.uppercase(Locale.ENGLISH).replace(Regex("\\s+"), " "),
                DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
            date.atTime(time).atZone(nairobi).toInstant().toEpochMilli()
        }.getOrNull()
    }
}
