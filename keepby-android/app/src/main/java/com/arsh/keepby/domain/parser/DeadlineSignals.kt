package com.arsh.keepby.domain.parser

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.domain.reminder.RepeatUnit
import java.time.LocalDate
import java.util.Locale

/** High-specificity signals take precedence over generic receipt and code keywords. */
internal object DeadlineSignals {
    private val renewal = Regex("""(?i)\b(?:renews(?: automatically)?(?: on| at)?|renewal date|next (?:payment|billing|charge)(?: date| on)?|trial (?:ends|expires)|will be charged on)\b""")
    private val subscription = Regex("""(?i)\b(?:subscription|membership renewal|auto[- ]?renewal|recurring payment|free trial|monthly plan|annual plan)\b""")
    private val due = Regex("""(?i)\b(?:payment due(?: date)?|due (?:date|by|on)|pay (?:before|by)|last date (?:for|of) payment|bill due|due(?=\s*:))\b""")
    private val bill = Regex("""(?i)\b(?:amount due|balance due|total due|electricity bill|water bill|utility bill|credit card statement|bill amount|bill payment|broadband bill)\b""")
    private val coupon = Regex("""(?i)\b(?:coupon|promo(?:tional)? code|promo voucher|discount code|voucher|gutschein|use code|offer code)\b""")
    private val other = Regex("""(?i)\b(?:gift card|tracking code|boarding pass|otp|wi-fi|password|pnr)\b""")
    private val expiration = Regex("""(?i)\b(?:valid (?:until|till|through|thru|to)|expires?(?: on)?|expiry(?: date)?|use by|redeem by|offer ends)\b""")
    private val price = Regex("""(?i)\b(?:amount (?:due|payable)|total due|balance due|bill amount|next charge|renewal (?:price|amount)|subscription fee|plan price|payable amount)\b""")
    private val couponValue = Regex("""(?i)\b(?:promo(?:tional)? code|discount code|coupon code|voucher code|use code|offer code|code|(?:promo|coupon|voucher)(?=\s*[:#=-]))[ \t]*[:#=-]?[ \t]*(?:\r?\n[ \t]*)?([a-z0-9][a-z0-9_-]{2,31})\b""")
    private val receipt = Regex("""(?i)\b(?:return window|return by|order total|subtotal|warranty|amount paid)\b""")
    private val repeated = Regex("""(?i)\bevery\s+(\d{1,3})\s+(day|week|month|year)s?\b""")

    fun containsReceiptDiscount(text: String) = receipt.containsMatchIn(text) && coupon.containsMatchIn(text)

    fun detect(text: String): CaptureCategory? = when {
        renewal.containsMatchIn(text) || subscription.containsMatchIn(text) -> CaptureCategory.SUBSCRIPTION
        due.containsMatchIn(text) || bill.containsMatchIn(text) -> CaptureCategory.BILL
        coupon.containsMatchIn(text) && !other.containsMatchIn(text) && !receipt.containsMatchIn(text) -> CaptureCategory.COUPON
        else -> null
    }

    fun code(text: String): String? = couponValue.findAll(text)
        .map { it.groupValues[1] }
        .firstOrNull { it.lowercase(Locale.ROOT) !in setOf("code", "voucher", "offer", "coupon", "expires", "valid", "available", "expiry", "discount", "details", "applied") }

    fun deadline(text: String, category: CaptureCategory, dates: DateExtractor, locale: Locale): LocalDate? {
        val labels = when (category) {
            CaptureCategory.BILL -> listOf(due)
            CaptureCategory.SUBSCRIPTION -> listOf(renewal, due, expiration)
            CaptureCategory.COUPON -> listOf(expiration)
            else -> return null
        }
        for (label in labels) {
            for (suffix in labelledValues(text, label)) {
                dates.extractLocalDates(suffix, locale).firstOrNull()?.let { return it }
            }
        }
        return null
    }

    fun amount(text: String, extractor: MoneyExtractor): ExtractedMoney? =
        labelledValues(text, price).firstNotNullOfOrNull(extractor::extractTotal)

    // ML Kit often puts a field and its value on consecutive lines.
    private fun labelledValues(text: String, label: Regex): Sequence<String> = sequence {
        val lines = text.lines()
        lines.forEachIndexed { index, line ->
            val match = label.find(line) ?: return@forEachIndexed
            val value = line.substring(match.range.last + 1).trim(' ', ':', '-', '\t')
            if (value.isNotBlank()) yield(value)
            if (value.isBlank() || value.equals("on", true)) {
                lines.getOrNull(index + 1)?.let { yield(it) }
            }
        }
    }

    fun frequency(text: String): Pair<RepeatUnit, Int>? {
        repeated.find(text)?.let {
            val count = it.groupValues[1].toInt()
            if (count in 1..365) return RepeatUnit.valueOf(it.groupValues[2].uppercase(Locale.ROOT)) to count
        }
        return when {
            Regex("""(?i)\b(?:annual(?:ly)?|yearly|per year|every year)\b|/year\b""").containsMatchIn(text) -> RepeatUnit.YEAR to 1
            Regex("""(?i)\bquarterly\b""").containsMatchIn(text) -> RepeatUnit.MONTH to 3
            Regex("""(?i)\b(?:monthly|every month|per month)\b|/mo(?:nth)?\b""").containsMatchIn(text) -> RepeatUnit.MONTH to 1
            Regex("""(?i)\b(?:weekly|every week|per week)\b|/week\b""").containsMatchIn(text) -> RepeatUnit.WEEK to 1
            else -> null
        }
    }
}
