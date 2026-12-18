package com.robinmwaniki.studentfinance.capture

/**
 * Bounds untrusted notification payloads before regex parsing or persistence.
 * Oversized notifications are ignored rather than parsed from truncated text.
 */
internal object NotificationTextLimiter {
    const val MAX_NOTIFICATION_TEXT_LENGTH = 8_000

    fun combine(
        title: CharSequence?,
        body: CharSequence?,
        lines: Array<out CharSequence>?,
        bigText: CharSequence?
    ): String? {
        val parts = sequenceOf(title, body) +
            (lines?.asSequence() ?: emptySequence()) +
            sequenceOf(bigText)
        val result = StringBuilder()
        for (part in parts) {
            if (part.isNullOrEmpty()) continue
            val separatorLength = if (result.isEmpty()) 0 else 1
            if (result.length + separatorLength + part.length > MAX_NOTIFICATION_TEXT_LENGTH) {
                return null
            }
            if (separatorLength == 1) result.append(' ')
            result.append(part)
        }
        return result.toString().trim().takeIf { it.isNotBlank() }
    }
}
