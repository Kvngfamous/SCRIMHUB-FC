package com.example

import com.example.domain.ChatModerationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatModerationEngineTest {

    @Test
    fun cleanMessageIsAllowed() {
        val result = ChatModerationEngine.validateAndSanitize(
            rawText = "GGs bro, room code ready?",
            lastSentAtMillis = 0L,
            nowMillis = 10_000L
        )
        assertTrue(result is ChatModerationEngine.ValidationResult.Allowed)
        val allowed = result as ChatModerationEngine.ValidationResult.Allowed
        assertFalse(allowed.wasCensored)
        assertEquals("GGs bro, room code ready?", allowed.cleanText)
    }

    @Test
    fun externalLinksPhoneNumbersAndPaymentTermsAreBlocked() {
        val link = ChatModerationEngine.validateAndSanitize("join https://scam.xyz", 0L, 10_000L)
        assertTrue(link is ChatModerationEngine.ValidationResult.Blocked)

        val phone = ChatModerationEngine.validateAndSanitize("whatsapp +234 803 123 4567", 0L, 10_000L)
        assertTrue(phone is ChatModerationEngine.ValidationResult.Blocked)

        val bank = ChatModerationEngine.validateAndSanitize("send money to my account number", 0L, 10_000L)
        assertTrue(bank is ChatModerationEngine.ValidationResult.Blocked)
    }

    @Test
    fun profanityIsMaskedAndRateLimitEnforced() {
        val profanity = ChatModerationEngine.validateAndSanitize("that lag was shit", 0L, 10_000L)
        assertTrue(profanity is ChatModerationEngine.ValidationResult.Allowed)
        val allowed = profanity as ChatModerationEngine.ValidationResult.Allowed
        assertTrue(allowed.wasCensored)
        assertEquals("that lag was ****", allowed.cleanText)

        val tooFast = ChatModerationEngine.validateAndSanitize("hello", lastSentAtMillis = 9_500L, nowMillis = 10_000L)
        assertTrue(tooFast is ChatModerationEngine.ValidationResult.Blocked)
    }

    @Test
    fun postMatchWindowClosesAfter24Hours() {
        val now = 100_000_000L
        assertTrue(ChatModerationEngine.isWithinPostMatchWindow(now - 3_600_000L, now))
        assertFalse(ChatModerationEngine.isWithinPostMatchWindow(now - (25L * 3_600_000L), now))
    }
}
