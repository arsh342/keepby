package com.arsh.keepby.ui

import com.arsh.keepby.core.model.*
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import com.arsh.keepby.ui.capture.ManualEntry
import com.arsh.keepby.domain.reminder.agendaFor
import com.arsh.keepby.ui.vault.VaultUiState
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PhaseOneTest {
    private val zone = ZoneId.of("America/New_York")
    private val day = LocalDate.of(2027, 3, 14)
    private fun start(offset: Long) = day.plusDays(offset).atStartOfDay(zone).toInstant().toEpochMilli()
    private fun row(id: String, expiry: Long?, type: CaptureCategory = CaptureCategory.WARRANTY) =
        CaptureSummary(id, id, null, type, CaptureStatus.ACTIVE, null, null, null, expiry, 0, 0)
    private fun draft(type: CaptureCategory) =
        ManualEntry("  Test  ", type, day, LocalTime.of(15, 30), "  SAVE  ").draft("manual", zone)

    @Test fun weekUsesSevenLocalDaysAcrossDaylightSavingChange() {
        val rows = listOf(row("later", start(7)), row("old", start(0) - 1), row("none", null),
            row("last", start(7) - 1), row("today", start(0)))
        val agenda = agendaFor(rows, start(0), zone)
        assertEquals(2, agenda.weekCount)
        assertEquals(listOf("today", "last", "later"), agenda.upcoming.map { it.id })
        assertEquals(5, agenda.saved)
    }

    @Test fun ticketUsesEventDayInsteadOfNextDayCleanupCutoff() {
        val event = row("ticket", start(7), CaptureCategory.EVENT_TICKET).copy(eventStartEpochMs = start(6))
        val agenda = agendaFor(listOf(event), start(0), zone)
        assertEquals(1, agenda.weekCount)
        assertEquals(event, agenda.deadlines[day.plusDays(6)]?.single())
    }

    @Test fun manualCodeNeedsNoMediaAndLastsThroughTheDay() {
        val entry = draft(CaptureCategory.TEMP_CODE)
        assertEquals(IngestSource.MANUAL, entry.ingestSource)
        assertTrue(entry.mediaPath.isBlank())
        assertEquals("Test", entry.parsed.title)
        assertEquals("SAVE", entry.parsed.codeValue)
        assertEquals(start(1) - 1, entry.parsed.expiryEpochMs)
        assertNull(draft(CaptureCategory.RETURN_REFUND).parsed.codeValue)
    }

    @Test fun eventKeepsLocalTimeWhenRescheduled() {
        val event = draft(CaptureCategory.EVENT_TICKET).parsed
        assertEquals(event.expiryEpochMs, event.eventStartEpochMs)
        val picker = day.minusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val moved = DeadlinePolicy.moveManualDeadline(picker, event.eventStartEpochMs, zone)
        assertEquals(day.minusDays(1).atTime(15, 30), Instant.ofEpochMilli(moved).atZone(zone).toLocalDateTime())
        assertEquals(start(0) - 1, DeadlinePolicy.moveManualDeadline(picker, null, zone))
    }

    @Test fun categoryFilterRetainsCountsForOtherMatches() {
        val rows = listOf(row("receipt", start(1)), row("ticket", start(2), CaptureCategory.EVENT_TICKET))
        val vault = VaultUiState(category = CaptureCategory.WARRANTY, records = rows)
        assertEquals("receipt", vault.items.single().id)
        assertEquals(1, vault.counts[CaptureCategory.EVENT_TICKET])
        assertEquals(rows, vault.copy(category = null).items)
    }
}
