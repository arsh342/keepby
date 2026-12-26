package com.arsh.keepby.domain.parser

import com.arsh.keepby.core.model.CaptureCategory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

@Serializable
private data class CaptureFixture(
    val id: String,
    val locale: String,
    val capturedEpochMs: Long,
    val inputText: String,
    val expectedCategory: String,
    val expectedCurrency: String? = null,
    val expectedAmountMinor: Long? = null,
    val expectedOrderId: String? = null,
    val expectedSerial: String? = null,
    val expectedCode: String? = null,
    val expectedPurchaseDate: String? = null,
    val expectedExpiryDate: String? = null,
)

class CaptureParserTest {
    private val parser = CaptureParser(DateExtractor(), MoneyExtractor())
    private val json = Json { ignoreUnknownKeys = true }
    private val utc = ZoneOffset.UTC

    @Test
    fun allSampleFixturesPass() {
        val stream = javaClass.classLoader?.getResourceAsStream("fixtures/sample_captures.json")
        assertNotNull("Missing sample_captures.json fixture resource", stream)
        val raw = stream!!.bufferedReader().use { it.readText() }
        val fixtures = json.decodeFromString<List<CaptureFixture>>(raw)
        assertTrue("Expected at least 40 fixtures", fixtures.size >= 40)

        for (fx in fixtures) {
            val locale = Locale.forLanguageTag(fx.locale)
            val result = parser.parse(
                rawText = fx.inputText,
                locale = locale,
                capturedEpochMs = fx.capturedEpochMs,
                zoneId = utc,
            )
            assertEquals("[${fx.id}] category", CaptureCategory.valueOf(fx.expectedCategory), result.category)
            fx.expectedCurrency?.let { assertEquals("[${fx.id}] currency", it, result.currencyCode) }
            fx.expectedAmountMinor?.let { assertEquals("[${fx.id}] amountMinor", it, result.amountMinor) }
            fx.expectedOrderId?.let { assertEquals("[${fx.id}] orderId", it, result.orderId) }
            fx.expectedSerial?.let { assertEquals("[${fx.id}] serial", it, result.serialOrImei) }
            fx.expectedCode?.let { assertEquals("[${fx.id}] code", it, result.codeValue) }
            fx.expectedPurchaseDate?.let { expected ->
                val actual = result.purchaseEpochMs?.let { Instant.ofEpochMilli(it).atZone(utc).toLocalDate().toString() }
                assertEquals("[${fx.id}] purchaseDate", expected, actual)
            }
            fx.expectedExpiryDate?.let { expected ->
                val actual = result.expiryEpochMs?.let { Instant.ofEpochMilli(it).atZone(utc).toLocalDate().toString() }
                assertEquals("[${fx.id}] expiryDate", expected, actual)
            }
        }
    }

    @Test
    fun retailerRuleOverridesDefaultReturnWindow() {
        val rules = listOf(
            RetailerRuleHint(
                merchantKey = "flipkart",
                displayName = "Flipkart",
                aliases = listOf("flipkart.com"),
                returnDays = 7,
                warrantyMonths = 12,
            ),
        )
        val result = parser.parse(
            rawText = """Flipkart
Order ID: OD123456789
Date: 10/12/2026
Total: ₹999.00""",
            locale = Locale.forLanguageTag("en-IN"),
            capturedEpochMs = 1798070400000L,
            defaultReturnDays = 30,
            retailerRules = rules,
            zoneId = utc,
        )
        val purchase = Instant.ofEpochMilli(result.purchaseEpochMs!!).atZone(utc).toLocalDate()
        val expiry = Instant.ofEpochMilli(result.expiryEpochMs!!).atZone(utc).toLocalDate()
        assertEquals("flipkart", result.matchedRetailerKey)
        assertEquals(purchase.plusDays(7), expiry)
    }

    @Test
    fun emptyOcrProducesLowConfidenceWarning() {
        val result = parser.parse("", Locale.US, 1798070400000L, zoneId = utc)
        assertTrue(result.confidence < 0.5f)
        assertTrue(result.warnings.isNotEmpty())
    }
}
