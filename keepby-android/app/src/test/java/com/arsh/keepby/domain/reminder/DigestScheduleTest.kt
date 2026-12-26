package com.arsh.keepby.domain.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

class DigestScheduleTest {
    @Test fun summariesWithUpcomingItemsOpenHomeEvenWhenCleanupIsEmpty() {
        assertEquals(NotificationHelper.ROUTE_HOME, digestRoute(1))
        assertEquals(NotificationHelper.ROUTE_TRIAGE, digestRoute(0))
    }

    private val utc = ZoneOffset.UTC

    private fun epoch(dateTime: String): Long =
        LocalDateTime.parse(dateTime).toInstant(utc).toEpochMilli()

    @Test
    fun nextRunIsTodayWhenDigestTimeHasNotPassed() {
        val now = epoch("2026-12-24T09:00:00")
        assertEquals(
            epoch("2026-12-24T20:30:00"),
            DigestSchedule.nextRunEpochMs(now, hour = 20, minute = 30, zoneId = utc),
        )
    }

    @Test
    fun nextRunIsTomorrowWhenDigestTimeAlreadyPassed() {
        val now = epoch("2026-12-24T21:00:00")
        assertEquals(
            epoch("2026-12-25T20:30:00"),
            DigestSchedule.nextRunEpochMs(now, hour = 20, minute = 30, zoneId = utc),
        )
    }

    @Test
    fun nextRunAtExactDigestTimeRollsToTomorrow() {
        val now = epoch("2026-12-24T20:30:00")
        assertEquals(
            epoch("2026-12-25T20:30:00"),
            DigestSchedule.nextRunEpochMs(now, hour = 20, minute = 30, zoneId = utc),
        )
    }

    @Test
    fun initialDelayMatchesNextRunOffset() {
        val now = epoch("2026-12-24T18:30:00")
        assertEquals(
            2L * 3_600_000L,
            DigestSchedule.initialDelayMs(now, hour = 20, minute = 30, zoneId = utc),
        )
    }

    @Test
    fun digestDueOnlyAtOrAfterConfiguredTime() {
        val before = epoch("2026-12-24T20:29:00")
        val at = epoch("2026-12-24T20:30:00")
        assertFalse(DigestSchedule.isDigestDue(before, 20, 30, lastDigestDateKey = null, zoneId = utc))
        assertTrue(DigestSchedule.isDigestDue(at, 20, 30, lastDigestDateKey = null, zoneId = utc))
    }

    @Test
    fun digestNotDueTwiceOnSameDay() {
        val now = epoch("2026-12-24T20:45:00")
        assertFalse(
            DigestSchedule.isDigestDue(now, 20, 30, lastDigestDateKey = "2026-12-24", zoneId = utc),
        )
        assertTrue(
            DigestSchedule.isDigestDue(now, 20, 30, lastDigestDateKey = "2026-12-23", zoneId = utc),
        )
    }

    @Test
    fun todayKeyUsesZoneLocalDate() {
        // 2026-12-24T23:30Z is already 2026-12-25 in UTC+2.
        val now = epoch("2026-12-24T23:30:00")
        assertEquals(
            "2026-12-25",
            DigestSchedule.todayKey(now, ZoneOffset.ofHours(2)),
        )
        assertEquals(
            Instant.ofEpochMilli(now).atZone(utc).toLocalDate().toString(),
            DigestSchedule.todayKey(now, utc),
        )
    }
}
