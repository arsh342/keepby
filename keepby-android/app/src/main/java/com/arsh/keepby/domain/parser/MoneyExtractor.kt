package com.arsh.keepby.domain.parser

import java.util.Locale
import kotlin.math.roundToLong

data class ExtractedMoney(
    val amountMinor: Long,
    val currencyCode: String,
)

/**
 * Extracts grand total monetary values across USD ($), INR (₹ / Rs), GBP (£), and EUR (€).
 * Supports US/IN dot decimals (18,499.00), EU comma decimals (1.299,00 / 89,99 €), and trailing symbols.
 * Prioritizes lines matching total keywords over subtotals, taxes, MRP, or discounts.
 */
class MoneyExtractor {
    private data class Candidate(val priority: Int, val amountMinor: Long, val currencyCode: String)

    fun extractTotal(rawText: String): ExtractedMoney? {
        val candidates = mutableListOf<Candidate>()
        var previousTotal = false
        for (line in rawText.lineSequence().filter { it.isNotBlank() }) {
            val lower = line.lowercase(Locale.ROOT)
            val hasSkip = SKIP_TOTAL_KEYWORDS.any { it in lower }
            val hasTotal = TOTAL_KEYWORDS.any { it in lower } || TOTAL_WORD_REGEX.containsMatchIn(lower)
            val priority = when {
                (hasTotal || previousTotal) && !hasSkip -> 2
                hasSkip -> -1
                else -> 0
            }
            previousTotal = hasTotal && !hasSkip && lower.none { it.isDigit() }
            PREFIX_MONEY_REGEX.findAll(line).forEach { m ->
                parseNumberToMinor(m.groupValues[2])?.let { minor ->
                    candidates += Candidate(priority, minor, resolveCurrency(m.groupValues[1]))
                }
            }
            SUFFIX_MONEY_REGEX.findAll(line).forEach { m ->
                parseNumberToMinor(m.groupValues[1])?.let { minor ->
                    candidates += Candidate(priority, minor, resolveCurrency(m.groupValues[2]))
                }
            }
        }
        val best = candidates.maxWithOrNull(compareBy<Candidate>({ it.priority }, { it.amountMinor }))
        return best?.let { ExtractedMoney(it.amountMinor, it.currencyCode) }
    }

    private fun parseNumberToMinor(raw: String): Long? {
        val normalized = when {
            raw.contains(',') && raw.contains('.') -> {
                if (raw.lastIndexOf(',') > raw.lastIndexOf('.')) {
                    raw.replace(".", "").replace(',', '.')
                } else {
                    raw.replace(",", "")
                }
            }
            raw.contains(',') -> {
                val parts = raw.split(',')
                if (parts.last().length in 1..2) {
                    parts.dropLast(1).joinToString("") + "." + parts.last()
                } else {
                    raw.replace(",", "")
                }
            }
            else -> raw
        }
        return normalized.toDoubleOrNull()?.let { (it * 100.0).roundToLong() }
    }

    private fun resolveCurrency(token: String): String {
        val upper = token.uppercase(Locale.ROOT)
        return when {
            upper.contains('₹') || upper.startsWith("RS") || upper == "INR" -> "INR"
            upper.contains('£') || upper == "GBP" -> "GBP"
            upper.contains('€') || upper == "EUR" -> "EUR"
            else -> "USD"
        }
    }

    companion object {
        private val PREFIX_MONEY_REGEX = Regex(
            "(?i)(₹|Rs\\.?|INR|USD|GBP|EUR|\\$|£|€)\\s*([0-9]{1,3}(?:[.,][0-9]{2,3})*(?:[.,][0-9]{1,2})?(?![0-9])|[0-9]+(?:[.,][0-9]{1,2})?)"
        )
        private val SUFFIX_MONEY_REGEX = Regex(
            "(?i)([0-9]{1,3}(?:[.,][0-9]{2,3})*(?:[.,][0-9]{1,2})?(?![0-9])|[0-9]+(?:[.,][0-9]{1,2})?)\\s*(€|£|\\$|INR|USD|GBP|EUR)(?!\\w)"
        )
        private val TOTAL_WORD_REGEX = Regex("\\btotal\\b")
        private val TOTAL_KEYWORDS = listOf(
            "grand total", "order total", "total paid", "amount paid",
            "net payable", "total due", "total:", "gesamt", "summe",
        )
        private val SKIP_TOTAL_KEYWORDS = listOf(
            "subtotal", "sub-total", "discount", "cashback", "tax:", "gst:", "vat:", "mrp:",
        )
    }
}
