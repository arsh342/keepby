package com.arsh.keepby

import com.arsh.keepby.ads.PlacementReport
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.domain.reminder.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class ReminderGrowthTest {
    @Test fun returnTitleUsesLocalDaysEvenInsideTheThreeDayWindow() {
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        val expiry = Instant.parse("2026-12-28T18:29:59Z").toEpochMilli()
        fun title(day: Int) = returnAlertTitle(expiry, Instant.parse("2026-12-${day}T04:06:00Z").toEpochMilli(), zone)
        assertEquals("Return closes in 2 days", title(26))
        assertEquals("Return closes tomorrow", title(27))
        assertEquals("Return closes today", title(28))
    }

    @Test fun weeklySummaryHandlesDelayedWorkAndSkipsDuplicates() {
        val monday = Instant.parse("2027-01-11T20:00:00Z").toEpochMilli()
        fun due(offset: Int, last: String? = null, day: Int = 1) =
            DigestSchedule.weeklyDue(monday + offset * 3_600_000L, day, 20, 0, last, ZoneOffset.UTC)
        assertFalse(due(-1))
        assertTrue(due(0))
        assertTrue(due(12))
        assertFalse(due(12, "2027-01-11"))
        assertFalse(due(12, "2027-01-12"))
        assertFalse(due(19))
        assertFalse(due(0, day = 0))
    }

    @Test fun snoozeExpiresAtEventStartEvenIfTicketRemainsAvailable() {
        val alert = DeadlinePolicy.alertDeadline(200L, 100L)
        assertEquals(100L, alert)
        assertFalse(ReminderAction.current(100, alert, 2, 2, 101))
        assertFalse(ReminderAction.current(200, alert, 2, 2, 90))
        assertEquals(200L, DeadlinePolicy.alertDeadline(200L, null))
        assertNull(DeadlinePolicy.alertDeadline(null, 100L))
    }

    @Test fun snoozeRequiresTheSameLiveDeadline() {
        assertTrue(ReminderAction.current(100, 100, 2, 3, 99))
        assertFalse(ReminderAction.current(100, 101, 2, 3, 99))
        assertFalse(ReminderAction.current(100, 100, 2, 0, 99))
        assertFalse(ReminderAction.current(100, 100, 2, 3, 100))
        assertFalse(ReminderAction.current(100, 100, 2, 3 or AlertScheduler.STAGE_DONE, 99))
    }

    @Test fun warrantyLeadCanBePersonalizedOrDisabled() {
        fun stage(lead: Int) = DeadlinePolicy.stage(CaptureCategory.WARRANTY, 10 * 86400000L, null, 0, lead)
        assertEquals(0, stage(0))
        assertEquals(0, stage(7))
        assertEquals(AlertScheduler.STAGE_WARRANTY, stage(30))
    }

    @Test fun placementReportSeparatesCurrenciesAndMatureReturnWindows() {
        val report = PlacementReport.summarize(mapOf(
            "1/visit" to 1L, "2/visit" to 1L, "8/visit" to 1L,
            "1/Reward · Claim/views" to 2L, "1/Reward · Claim/earned" to 1L,
            "1/Reward · Claim/paid-INR" to 100000L, "2/Reward · Claim/paid-USD" to 32000L,
        ), 8)
        assertTrue(report.contains("50% completion"))
        assertTrue(report.contains("INR 0.100000"))
        assertTrue(report.contains("USD 0.032000"))
        assertTrue(report.contains("7 day(s)\nAd days 1/1 · Other days —"))
        assertTrue(report.contains("1 day(s)\nAd days 1/1 · Other days 0/1"))
    }
}
