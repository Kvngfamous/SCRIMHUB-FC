package com.example.domain

/**
 * Pure Kotlin safety & anti-scam moderation filter for 1-on-1 match chat:
 * - Blocks external links, phone numbers, and off-app payment/bank terms.
 * - Masks or blocks toxic profanity.
 * - Enforces length cap and send rate-limiting.
 */
object ChatModerationEngine {

    const val MAX_MESSAGE_LENGTH = 240
    const val MIN_INTERVAL_MS = 1_200L
    const val POST_MATCH_WINDOW_MS = 24L * 60L * 60L * 1000L

    private val LINK_REGEX = Regex(
        pattern = "(https?://|www\\.|\\bwa\\.me\\b|\\bt\\.me\\b|\\bdiscord\\.gg\\b|\\bbit\\.ly\\b|\\b[a-z0-9-]+\\.(com|net|org|io|gg|app|xyz|ng|uk)\\b)",
        option = RegexOption.IGNORE_CASE
    )
    private val PHONE_REGEX = Regex("(\\+?\\d[\\d\\s\\-()]{7,}\\d)")
    private val PAYMENT_TERMS = listOf(
        "account number", "acct number", "acct no", "bank account",
        "send money", "wire transfer", "opay", "palmpay", "kuda",
        "cashapp", "venmo", "zelle", "paypal", "usdt", "bitcoin", "crypto", "iban"
    )
    private val BLOCKED_SLURS = listOf(
        "nigger", "faggot", "retard", "kys", "kill yourself"
    )
    private val MASKED_PROFANITY = listOf(
        "fuck", "shit", "bitch", "asshole", "bastard", "dickhead", "stfu"
    )

    sealed class ValidationResult {
        data class Allowed(val cleanText: String, val wasCensored: Boolean) : ValidationResult()
        data class Blocked(val reason: String) : ValidationResult()
    }

    fun validateAndSanitize(
        rawText: String,
        lastSentAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): ValidationResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Blocked("Type a message before sending.")
        }
        if (trimmed.length > MAX_MESSAGE_LENGTH) {
            return ValidationResult.Blocked("Message too long (max $MAX_MESSAGE_LENGTH characters).")
        }
        if (lastSentAtMillis > 0L && (nowMillis - lastSentAtMillis) < MIN_INTERVAL_MS) {
            return ValidationResult.Blocked("Slow down — wait a moment before sending again.")
        }
        val lower = trimmed.lowercase()
        if (BLOCKED_SLURS.any { it in lower }) {
            return ValidationResult.Blocked("Message blocked for abusive language.")
        }
        if (LINK_REGEX.containsMatchIn(trimmed)) {
            return ValidationResult.Blocked("External links are blocked in match chat to prevent scams.")
        }
        if (PHONE_REGEX.containsMatchIn(trimmed)) {
            return ValidationResult.Blocked("Phone numbers and long digit strings are blocked for safety.")
        }
        if (PAYMENT_TERMS.any { it in lower }) {
            return ValidationResult.Blocked("Off-app payment or bank details are not allowed in chat.")
        }

        var sanitized = trimmed
        var censored = false
        MASKED_PROFANITY.forEach { word ->
            val regex = Regex("\\b${Regex.escape(word)}\\b", RegexOption.IGNORE_CASE)
            if (regex.containsMatchIn(sanitized)) {
                censored = true
                sanitized = regex.replace(sanitized) { match -> "*".repeat(match.value.length) }
            }
        }
        return ValidationResult.Allowed(cleanText = sanitized, wasCensored = censored)
    }

    fun isWithinPostMatchWindow(lastMatchAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return (nowMillis - lastMatchAtMillis) <= POST_MATCH_WINDOW_MS
    }
}
