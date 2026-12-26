package com.arsh.keepby.domain.reminder

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class RepeatUnit(val label: String, val unit: ChronoUnit) {
    DAY("Day", ChronoUnit.DAYS),
    WEEK("Week", ChronoUnit.WEEKS),
    MONTH("Month", ChronoUnit.MONTHS),
    YEAR("Year", ChronoUnit.YEARS),
}

data class RepeatSchedule(val anchor: LocalDate, val unit: RepeatUnit, val interval: Int) {
    init { require(interval in 1..365) }

    // Always calculate from the original date so February cannot permanently shift the 31st.
    fun onOrAfter(day: LocalDate): LocalDate {
        val index = unit.unit.between(anchor, day).coerceAtLeast(0L) / interval
        val candidate = anchor.plus(index * interval, unit.unit)
        return if (candidate < day) anchor.plus((index + 1) * interval, unit.unit) else candidate
    }

    fun nextExpiry(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return DeadlinePolicy.manualDeadline(onOrAfter(today), null, zone)
    }
}

fun reminderDue(expiry: Long, now: Long, leadDays: Int, zone: ZoneId = ZoneId.systemDefault()): Boolean {
    if (leadDays < 0 || expiry <= now) return false
    val date = Instant.ofEpochMilli(expiry).atZone(zone).toLocalDate()
    return now >= date.minusDays(leadDays.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
}
