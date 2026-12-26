package com.arsh.keepby.domain.parser

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Locale-aware date parser supporting:
 * - ISO: yyyy-MM-dd / yyyy/MM/dd
 * - Dotted European: dd.MM.yyyy
 * - Numeric slash/dash: US (MM/dd/yy(yy)) vs UK/IN/AU/CA/EU (dd/MM/yy(yy))
 * - Month-name formats: "14 Jan 2027", "14 January 2027", "Jan 14, 2027"
 */
class DateExtractor {
    fun extractLocalDates(rawText: String, locale: Locale): List<LocalDate> {
        val found = linkedSetOf<LocalDate>()
        val isMonthFirst = locale.country.equals("US", ignoreCase = true)

        ISO_REGEX.findAll(rawText).forEach { m ->
            runCatching {
                LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.getOrNull()?.let(found::add)
        }

        DOT_REGEX.findAll(rawText).forEach { m ->
            runCatching {
                LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())
            }.getOrNull()?.let(found::add)
        }

        SLASH_REGEX.findAll(rawText).forEach { m ->
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            val yRaw = m.groupValues[3].toInt()
            val year = if (yRaw < 100) 2000 + yRaw else yRaw
            val (month, day) = when {
                a > 12 -> b to a
                b > 12 -> a to b
                isMonthFirst -> a to b
                else -> b to a
            }
            runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let(found::add)
        }

        DMY_NAME_REGEX.findAll(rawText).forEach { m ->
            val day = m.groupValues[1].toInt()
            val month = MONTHS[m.groupValues[2].lowercase(Locale.ROOT)] ?: return@forEach
            val year = m.groupValues[3].toInt()
            runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let(found::add)
        }

        MDY_NAME_REGEX.findAll(rawText).forEach { m ->
            val month = MONTHS[m.groupValues[1].lowercase(Locale.ROOT)] ?: return@forEach
            val day = m.groupValues[2].toInt()
            val year = m.groupValues[3].toInt()
            runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let(found::add)
        }

        return found.sorted()
    }

    fun extractAll(rawText: String, locale: Locale, @Suppress("UnusedFormalParameter") fallbackEpochMs: Long): List<Long> {
        val zone = ZoneId.systemDefault()
        return extractLocalDates(rawText, locale).map { it.atStartOfDay(zone).toInstant().toEpochMilli() }
    }

    companion object {
        private val MONTHS = mapOf(
            "jan" to 1, "january" to 1,
            "feb" to 2, "february" to 2,
            "mar" to 3, "march" to 3,
            "apr" to 4, "april" to 4,
            "may" to 5,
            "jun" to 6, "june" to 6,
            "jul" to 7, "july" to 7,
            "aug" to 8, "august" to 8,
            "sep" to 9, "sept" to 9, "september" to 9,
            "oct" to 10, "october" to 10,
            "nov" to 11, "november" to 11,
            "dec" to 12, "december" to 12,
        )
        private val ISO_REGEX = Regex("\\b(20\\d{2})[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12]\\d|3[01])\\b")
        private val DOT_REGEX = Regex("\\b(0?[1-9]|[12]\\d|3[01])\\.(0?[1-9]|1[0-2])\\.(20\\d{2})\\b")
        private val SLASH_REGEX = Regex("\\b(0?[1-9]|[12]\\d|3[01])[-/](0?[1-9]|[12]\\d|3[01])[-/](20\\d{2}|\\d{2})\\b")
        private val DMY_NAME_REGEX = Regex(
            "(?i)\\b(0?[1-9]|[12]\\d|3[01])\\s+" +
                "(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)" +
                ",?\\s+(20\\d{2})\\b"
        )
        private val MDY_NAME_REGEX = Regex(
            "(?i)\\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)" +
                "\\s+(0?[1-9]|[12]\\d|3[01]),?\\s+(20\\d{2})\\b"
        )
    }
}
