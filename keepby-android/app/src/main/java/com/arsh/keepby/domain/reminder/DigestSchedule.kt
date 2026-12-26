package com.arsh.keepby.domain.reminder

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pure scheduling math for the daily digest (no Android dependencies, unit-testable).
 *
 * The periodic sweep is scheduled to target the user-configured
 * digest time (hour + minute) and the next runs 12h later for deadline alerts.
 * The digest notification itself is posted at most once per local calendar day,
 * at the first sweep at/after the configured time.
 */
object DigestSchedule {

    fun nextRunEpochMs(
        nowEpochMs: Long,
        hour: Int,
        minute: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val candidate = LocalDateTime.of(now.toLocalDate(), digestTime(hour, minute)).atZone(zoneId)
        val next = if (candidate.toInstant().toEpochMilli() > nowEpochMs) {
            candidate
        } else {
            candidate.plusDays(1)
        }
        return next.toInstant().toEpochMilli()
    }

    fun initialDelayMs(
        nowEpochMs: Long,
        hour: Int,
        minute: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long = (nextRunEpochMs(nowEpochMs, hour, minute, zoneId) - nowEpochMs).coerceAtLeast(0L)

    fun weeklyDue(now: Long, day: Int, hour: Int, minute: Int, last: String?, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (day !in 1..7) return false
        val local = Instant.ofEpochMilli(now).atZone(zone)
        val target = local.toLocalDate().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.of(day)))
        val scheduled = target.atTime(digestTime(hour, minute)).atZone(zone)
        return !local.isBefore(scheduled) && local.isBefore(scheduled.plusHours(18)) &&
            (last == null || last < target.toString())
    }

    fun isDigestDue(
        nowEpochMs: Long,
        hour: Int,
        minute: Int,
        lastDigestDateKey: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        if (now.toLocalTime() < digestTime(hour, minute)) return false
        return lastDigestDateKey != now.toLocalDate().toString()
    }

    fun todayKey(nowEpochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate().toString()

    fun todayKey(localDate: LocalDate): String = localDate.toString()

    private fun digestTime(hour: Int, minute: Int): LocalTime =
        LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
}

// Home includes upcoming manual and recurring items plus a shortcut to Cleanup.
// Go straight to Cleanup when every item in the summary has expired.
internal fun digestRoute(expiringCount: Int): String =
    if (expiringCount > 0) NotificationHelper.ROUTE_HOME else NotificationHelper.ROUTE_TRIAGE
