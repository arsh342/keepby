package com.arsh.keepby.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetailerRuleAliasesTest {

    @Test
    fun encodeDecodeRoundTripsAliases() {
        val aliases = listOf("amazon.com", "amazon.in", "Amazon India")
        assertEquals(aliases, RetailerRuleAliases.decode(RetailerRuleAliases.encode(aliases)))
    }

    @Test
    fun decodeTrimsBlanksAndDuplicates() {
        assertEquals(
            listOf("croma retail", "croma.com"),
            RetailerRuleAliases.decode(" croma retail , ,croma.com,\nCROMA RETAIL "),
        )
    }

    @Test
    fun decodeHandlesNullAndEmpty() {
        assertEquals(emptyList<String>(), RetailerRuleAliases.decode(null))
        assertEquals(emptyList<String>(), RetailerRuleAliases.decode(""))
        assertEquals(emptyList<String>(), RetailerRuleAliases.decode("   "))
    }

    @Test
    fun effectiveIncludesStoredAliasesDisplayNameAndSpacedKey() {
        val effective = RetailerRuleAliases.effective(
            storedAliases = RetailerRuleAliases.encode(listOf("reliancedigital.in")),
            displayName = "Reliance Digital",
            merchantKey = "reliance_digital",
        )
        assertTrue(effective.contains("reliancedigital.in"))
        assertTrue(effective.contains("Reliance Digital"))
        // Display name already covers the spaced key; result must stay deduplicated.
        assertEquals(effective.size, effective.map { it.lowercase() }.toSet().size)
    }

    @Test
    fun effectiveFallsBackForLegacyRowsWithoutStoredAliases() {
        val effective = RetailerRuleAliases.effective(
            storedAliases = null,
            displayName = "John Lewis",
            merchantKey = "john_lewis",
        )
        assertEquals(listOf("John Lewis"), effective)
    }
}
