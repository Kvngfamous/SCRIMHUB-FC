package com.example

import com.example.model.generatePlayerCode
import com.example.model.normalizePlayerCodeQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerCodeSearchTest {

    @Test
    fun playerCode_isDeterministicAndMatchesRuleFormat() {
        val codeA1 = generatePlayerCode("uid_alice_001")
        val codeA2 = generatePlayerCode("uid_alice_001")
        val codeB = generatePlayerCode("uid_bob_002")

        assertEquals(codeA1, codeA2)
        assertNotEquals(codeA1, codeB)
        assertTrue(codeA1.matches(Regex("^SHF-[A-Z0-9]{6}$")))
        assertTrue(codeB.matches(Regex("^SHF-[A-Z0-9]{6}$")))
    }

    @Test
    fun normalizePlayerCodeQuery_handlesSpacesLowercaseAndMissingPrefix() {
        assertEquals("SHF-4K9M2A", normalizePlayerCodeQuery("shf-4k9m2a"))
        assertEquals("SHF-4K9M2A", normalizePlayerCodeQuery("shf 4k9m2a"))
        assertEquals("SHF-4K9M2A", normalizePlayerCodeQuery("4k9m2a"))
        assertEquals("KAZEEM", normalizePlayerCodeQuery("  Kazeem "))
    }
}
