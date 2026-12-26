package com.arsh.keepby.domain.parser

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.ParsedCaptureResult
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

data class RetailerRuleHint(
    val merchantKey: String,
    val displayName: String,
    val aliases: List<String> = emptyList(),
    val returnDays: Int,
    val warrantyMonths: Int,
)

/**
 * Deterministic, pure-Kotlin OCR classifier and field extractor.
 * Zero Android dependencies -> fast JUnit testing against src/test/resources/fixtures/sample_captures.json.
 * See docs/05_OCR_PARSER_SPEC.md for full scoring matrix and rules.
 */
class CaptureParser(
    private val dateExtractor: DateExtractor,
    private val moneyExtractor: MoneyExtractor,
) {
    fun parse(
        rawText: String,
        locale: Locale,
        capturedEpochMs: Long,
        defaultReturnDays: Int = 14,
        defaultWarrantyMonths: Int = 12,
        retailerRules: List<RetailerRuleHint> = emptyList(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ParsedCaptureResult {
        val normalized = rawText.lowercase(Locale.ROOT)
        val detected = DeadlineSignals.detect(rawText)
        val money = if (detected?.tracksCost == true) {
            DeadlineSignals.amount(rawText, moneyExtractor) ?: moneyExtractor.extractTotal(rawText)
        } else moneyExtractor.extractTotal(rawText)
        val localDates = dateExtractor.extractLocalDates(rawText, locale)
        val orderId = ORDER_ID_REGEX.find(SPLIT_ID.replace(rawText, " "))?.groupValues?.getOrNull(1)
        val serial = SERIAL_REGEX.find(rawText)?.groupValues?.getOrNull(1)
        val code = if (detected == CaptureCategory.COUPON) DeadlineSignals.code(rawText)
            else CODE_REGEX.find(rawText)?.groupValues?.getOrNull(1)
        val url = URL_REGEX.find(rawText)?.value
        val category = detected ?: classify(normalized, hasSerial = serial != null)
        val matchedRetailer = matchRetailer(normalized, retailerRules)

        val effectiveReturnDays = matchedRetailer?.returnDays ?: defaultReturnDays
        val effectiveWarrantyMonths = matchedRetailer?.warrantyMonths?.takeIf { it > 0 } ?: defaultWarrantyMonths

        val captureLocalDate = Instant.ofEpochMilli(capturedEpochMs).atZone(zoneId).toLocalDate()
        val terms = if (category == CaptureCategory.RETURN_REFUND || category == CaptureCategory.WARRANTY)
            ReceiptTerms(rawText, dateExtractor, locale) else null
        val purchaseLocalDate = if (terms != null) terms.purchase ?: terms.unlabelled ?: captureLocalDate
            else localDates.firstOrNull() ?: captureLocalDate
        val printed = when (category) {
            CaptureCategory.RETURN_REFUND -> terms?.returnBy
            CaptureCategory.WARRANTY -> terms?.warrantyEnd
            else -> null
        }
        val days = terms?.days ?: effectiveReturnDays
        val labelledEventDate = if (category == CaptureCategory.EVENT_TICKET) {
            rawText.lineSequence()
                .filter { EVENT_DATE_LABEL.containsMatchIn(it) }
                .mapNotNull { dateExtractor.extractLocalDates(it, locale).firstOrNull() }
                .firstOrNull()
        } else null
        val eventDate = if (category == CaptureCategory.EVENT_TICKET) labelledEventDate ?: purchaseLocalDate else null
        val expiryLocalDate: LocalDate? = when (category) {
            CaptureCategory.RETURN_REFUND -> printed ?: purchaseLocalDate.plusDays(days.toLong())
            CaptureCategory.WARRANTY -> printed ?: purchaseLocalDate.plusMonths(effectiveWarrantyMonths.toLong())
            CaptureCategory.EVENT_TICKET -> eventDate
            CaptureCategory.BILL, CaptureCategory.SUBSCRIPTION, CaptureCategory.COUPON ->
                DeadlineSignals.deadline(rawText, category, dateExtractor, locale)
            CaptureCategory.REMINDER -> null
            CaptureCategory.TEMP_CODE -> localDates.firstOrNull() ?: captureLocalDate.plusDays(7L)
        }

        val purchaseMs = purchaseLocalDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val dates = expiryLocalDate?.let {
            com.arsh.keepby.domain.reminder.DeadlinePolicy.importDates(it, category, zoneId)
        }
        val expiryMs = dates?.expiry
        val vendor = matchedRetailer?.displayName ?: pickVendorLine(rawText)
        val warnings = mutableListOf<String>()
        if (!category.customAlert && localDates.isEmpty()) warnings += "No date detected; using default deadline window."
        if (rawText.isBlank()) warnings += "OCR returned empty text."

        val signalCount = listOf(localDates.isNotEmpty(), money != null, code != null, serial != null, orderId != null).count { it }
        val confidence = when {
            rawText.isBlank() -> 0.1f
            expiryMs == null -> 0.42f
            signalCount >= 2 -> 0.9f
            signalCount == 1 -> 0.72f
            else -> 0.42f
        }

        return ParsedCaptureResult(
            category = category,
            confidence = confidence,
            vendor = vendor,
            title = buildTitle(vendor, category, orderId, code),
            orderId = orderId,
            serialOrImei = serial,
            codeValue = code,
            amountMinor = money?.amountMinor,
            currencyCode = money?.currencyCode,
            purchaseEpochMs = purchaseMs,
            expiryEpochMs = expiryMs,
            eventStartEpochMs = dates?.eventStart,
            detectedUrl = url,
            matchedRetailerKey = matchedRetailer?.merchantKey,
            warnings = warnings,
            verifiedDeadline = when (category) {
                CaptureCategory.RETURN_REFUND -> printed != null ||
                    (terms?.purchase != null && confidence >= 0.9f && (terms.days != null || matchedRetailer != null))
                CaptureCategory.WARRANTY -> printed != null ||
                    (terms?.purchase != null && confidence >= 0.9f && (matchedRetailer?.warrantyMonths ?: 0) > 0)
                CaptureCategory.EVENT_TICKET -> labelledEventDate != null
                CaptureCategory.BILL, CaptureCategory.SUBSCRIPTION, CaptureCategory.COUPON -> expiryMs != null
                else -> false
            },
            deadlineHint = when {
                terms == null -> null
                printed != null -> "Deadline printed on the receipt"
                else -> {
                    val source = when {
                        terms.days != null && category == CaptureCategory.RETURN_REFUND -> "Receipt"
                        matchedRetailer != null && (category == CaptureCategory.RETURN_REFUND || matchedRetailer.warrantyMonths > 0) -> matchedRetailer.displayName
                        else -> "Your default"
                    }
                    val period = if (category == CaptureCategory.WARRANTY) "$effectiveWarrantyMonths months" else "$days days"
                    val origin = if (terms.purchase == null && terms.unlabelled == null) "import" else "purchase"
                    "$source · $period from $origin"
                }
            },
        )
    }

    private val EVENT_DATE_LABEL = Regex("event date|show date|showtime|departure date|journey date|performance date", RegexOption.IGNORE_CASE)

    private fun matchRetailer(lowerText: String, rules: List<RetailerRuleHint>): RetailerRuleHint? =
        rules.firstOrNull { rule ->
            val keys = buildList {
                add(rule.displayName.lowercase(Locale.ROOT))
                addAll(rule.aliases.map { it.lowercase(Locale.ROOT) })
            }
            keys.any { it.isNotBlank() && it in lowerText }
        }

    private fun pickVendorLine(rawText: String): String? =
        rawText.lineSequence()
            .map(String::trim)
            .firstOrNull { line ->
                val lower = line.lowercase(Locale.ROOT)
                line.length in 3..42 && NOISE_HEADERS.none { lower == it }
            }

    private fun buildTitle(vendor: String?, category: CaptureCategory, orderId: String?, code: String?): String =
        when {
            !vendor.isNullOrBlank() -> vendor
            !orderId.isNullOrBlank() -> "${category.displayLabel} #$orderId"
            !code.isNullOrBlank() -> "${category.displayLabel}: $code"
            else -> category.displayLabel
        }

    private fun classify(lowerText: String, hasSerial: Boolean): CaptureCategory {
        val warrantyScore = weightedHits(lowerText, WARRANTY_KEYWORDS) + if (hasSerial) 2 else 0
        val returnScore = weightedHits(lowerText, RETURN_KEYWORDS)
        val eventScore = weightedHits(lowerText, EVENT_KEYWORDS)
        val codeScore = if (returnScore > 0 && DeadlineSignals.containsReceiptDiscount(lowerText)) 0
            else weightedHits(lowerText, CODE_KEYWORDS)
        return listOf(
            CaptureCategory.WARRANTY to warrantyScore,
            CaptureCategory.EVENT_TICKET to eventScore,
            CaptureCategory.TEMP_CODE to codeScore,
            CaptureCategory.RETURN_REFUND to returnScore,
        ).maxBy { it.second }.first
    }

    private fun weightedHits(text: String, weights: Map<String, Int>): Int =
        weights.entries.sumOf { (kw, w) -> if (kw in text) w else 0 }

    companion object {
        private val WARRANTY_KEYWORDS = mapOf(
            "warranty" to 2, "guarantee" to 2, "serial" to 2, "imei" to 2,
            "s/n" to 2, "service center" to 2, "months coverage" to 2,
        )
        private val RETURN_KEYWORDS = mapOf(
            "return" to 1, "refund" to 1, "exchange" to 1, "invoice" to 1,
            "receipt" to 1, "order" to 1, "subtotal" to 1, "tax" to 1, "gst" to 1,
        )
        private val EVENT_KEYWORDS = mapOf(
            "ticket" to 2, "seat" to 1, "gate" to 1, "venue" to 1, "boarding" to 2,
            "pnr" to 2, "admit" to 1, "showtime" to 2, "flight" to 1, "train" to 1,
        )
        private val CODE_KEYWORDS = mapOf(
            "coupon" to 2, "promo" to 2, "voucher" to 2, "wi-fi" to 2, "wifi" to 2,
            "password" to 1, "otp" to 2, "tracking" to 2, "gift card" to 2, "gutschein" to 2,
        )
        private val NOISE_HEADERS = setOf("tax invoice", "invoice", "receipt", "order confirmation", "rechnung")

        private val SPLIT_ID = Regex("""(?i)(?<=[:#])[ \t]*\r?\n(?=[A-Z0-9-]*\d[A-Z0-9-]*\b)""")
        private val ORDER_ID_REGEX = Regex(
            "(?i)\\b(?:order|invoice|inv|bill|receipt)(?:[ \\t]*(?:id|no\\.?|number|#))?[ \\t]*[:#]?[ \\t]*((?=[A-Z0-9-]*\\d)[A-Z0-9][A-Z0-9-]{4,23})\\b"
        )
        private val SERIAL_REGEX = Regex(
            "(?i)(?:\\bs/n\\b|\\bserial(?:\\s*(?:no\\.?|number|#))?|\\bimei\\b)[ \\t]*:?[ \\t]*((?=[A-Z0-9-]*\\d)[A-Z0-9-]{6,22})\\b"
        )
        private val CODE_REGEX = Regex(
            "(?i)\\b(?:pnr|promo(?:\\s+code)?|voucher\\s+code|coupon\\s+code|otp\\s+code|tracking\\s+code|code)[ \\t]*[:#-][ \\t]*([A-Z0-9]{5,14})\\b"
        )
        private val URL_REGEX = Regex("https?://[^\\s)]+")
    }
}
