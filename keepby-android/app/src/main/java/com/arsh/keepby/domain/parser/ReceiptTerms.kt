package com.arsh.keepby.domain.parser

import java.time.LocalDate
import java.util.Locale

internal class ReceiptTerms(text: String, private val extractor: DateExtractor, private val locale: Locale) {
    private val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

    private fun labelled(pattern: Regex): LocalDate? {
        lines.forEachIndexed { index, line ->
            val match = pattern.find(line) ?: return@forEachIndexed
            val suffix = line.substring(match.range.last + 1).trim(' ', ':', '-')
            val value = suffix.ifBlank { lines.getOrNull(index + 1).orEmpty() }
            extractor.extractLocalDates(value, locale).firstOrNull()?.let { return it }
        }
        return null
    }

    val purchase = labelled(PURCHASE)
    val returnBy = labelled(RETURN)
    val warrantyEnd = labelled(WARRANTY)
    val days = WINDOW.find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..365 }
    val unlabelled = lines.asSequence().filterNot { NON_PURCHASE.containsMatchIn(it) }
        .flatMap { extractor.extractLocalDates(it, locale) }
        .firstOrNull { it != returnBy && it != warrantyEnd }
        ?: labelled(Regex("""(?i)\bdelivered(?: on)?\b"""))

    private companion object {
        val PURCHASE = Regex("""(?i)\b(?:purchase[d]?|invoice date|order date|ordered on|date of purchase)(?: date| on)?\b""")
        val RETURN = Regex("""(?i)\b(?:return(?:s|able)?|refund|exchange)(?: window)?(?: eligible)? (?:through|until|by|before|closes(?: on)?|deadline|ends(?: on)?)\b""")
        val WARRANTY = Regex("""(?i)\b(?:warranty|guarantee|coverage) (?:until|expires(?: on)?|ends(?: on)?|valid (?:until|through))\b""")
        val WINDOW = Regex("""(?i)\b(?:return(?:s)?|exchange|refund)(?: or (?:exchange|refund))?(?: accepted)?(?: within| window)\s*:?\s*(\d{1,3})\s*days?\b""")
        val NON_PURCHASE = Regex("""(?i)\b(?:deliver(?:ed|y)|dispatch(?:ed)?|shipped|shipping|printed|statement)\b""")
    }
}
