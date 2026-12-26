package com.arsh.keepby.domain.reminder

import com.arsh.keepby.core.model.*
import com.arsh.keepby.ui.capture.DeadlineOptions
import com.arsh.keepby.ui.capture.ManualEntry
import com.arsh.keepby.domain.reminder.agendaFor
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class RepeatScheduleTest {
    private val day = LocalDate.of(2027, 3, 14)
    private val zone = ZoneId.of("America/New_York")

    @Test fun calendarFixtures() {
        val input = requireNotNull(javaClass.getResourceAsStream("/fixtures/repeat_dates.json"))
        val fixtures = Json.decodeFromString<List<List<String>>>(input.bufferedReader().use { it.readText() })
        for ((anchor, unit, interval, today, expected) in fixtures) {
            val schedule = RepeatSchedule(LocalDate.parse(anchor), RepeatUnit.valueOf(unit), interval.toInt())
            assertEquals(LocalDate.parse(expected), schedule.onOrAfter(LocalDate.parse(today)))
        }
    }

    @Test fun alertsRespectLocalDayAndOptOut() {
        val due = DeadlinePolicy.manualDeadline(day, null, zone)
        val before = day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertFalse(reminderDue(due, before - 1, 1, zone))
        assertTrue(reminderDue(due, before, 1, zone))
        assertFalse(reminderDue(due, before, 0, zone))
        assertTrue(reminderDue(due, due - 1, 0, zone))
        assertFalse(reminderDue(due, due - 1, -1, zone))
        assertFalse(reminderDue(due, due + 1, 1, zone))
    }

    @Test fun defaultsAndMoney() {
        val plan = DeadlineOptions.defaults(CaptureCategory.SUBSCRIPTION)
        assertEquals(RepeatUnit.MONTH, plan.unit)
        assertEquals(12345L, plan.copy(amount = "123.45", currency = "INR").minor)
        assertEquals(1234L, plan.copy(amount = "1,234", currency = "KWD").minor)
        assertNull(plan.copy(amount = "1.99", currency = "JPY").minor)
        assertNull(plan.copy(amount = "1", currency = "ZZZ").minor)
        assertFalse(plan.copy(interval = "0").valid(CaptureCategory.BILL))
        assertFalse(plan.copy(interval = "366").valid(CaptureCategory.REMINDER))
        assertTrue(plan.copy(unit = null).valid(CaptureCategory.BILL))
    }

    @Test fun stopOrChangeRepeatPreservesOnlyMatchingAnchor() {
        val original = com.arsh.keepby.data.db.CaptureEntity(
            id = "bill", title = "Power", vendor = null, category = "BILL", status = "ACTIVE",
            ingestSource = "MANUAL", mediaPath = "", thumbnailPath = null, mimeType = "text/plain",
            fileSizeBytes = 0, ocrText = "", orderId = null, serialOrImei = null, codeValue = null,
            detectedUrl = null, amountMinor = 900L, currencyCode = "USD", purchaseEpochMs = null,
            expiryEpochMs = DeadlinePolicy.manualDeadline(day, null, ZoneId.systemDefault()),
            eventStartEpochMs = null, confidence = 1f, reminderStageSent = 0, calendarExported = false,
            notes = null, createdAtEpochMs = 0L, updatedAtEpochMs = 0L,
            repeatUnit = "MONTH", repeatInterval = 1, anchorDay = day.minusMonths(3).toEpochDay(), leadDays = 3,
        )
        val options = DeadlineOptions.from(original)
        val edit = options.copy(amount = "11.50").applyTo(original, original.expiryEpochMs)
        assertEquals(original.anchorDay, edit.anchorDay)
        assertEquals(1150L, edit.amountMinor)
        assertEquals(day.toEpochDay(), options.copy(interval = "3").applyTo(original, original.expiryEpochMs).anchorDay)
        val stopped = options.copy(unit = null, lead = -1).applyTo(original, original.expiryEpochMs)
        assertNull(stopped.repeatUnit)
        assertNull(stopped.anchorDay)
        assertEquals(-1, stopped.leadDays)
    }

    @Test fun couponKeepsCodeWithoutRepeating() {
        val entry = ManualEntry("Cafe", CaptureCategory.COUPON, day, LocalTime.NOON, " BEANS ")
        val draft = entry.draft("coupon", zone)
        assertEquals("BEANS", draft.parsed.codeValue)
        assertEquals(1, draft.leadDays)
        assertNull(draft.schedule)
    }

    @Test fun weekProjectsRepeatedCostsButListsSeriesOnce() {
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val bill = CaptureSummary("bill", "Milk", null, CaptureCategory.BILL, CaptureStatus.ACTIVE, null,
            5100L, "INR", start - 1, 0, start, schedule = RepeatSchedule(day, RepeatUnit.DAY, 2))
        val plan = bill.copy(id = "plan", currencyCode = "USD", schedule = RepeatSchedule(day, RepeatUnit.MONTH, 1))
        val agenda = agendaFor(listOf(bill, plan), start, zone)
        assertEquals(5, agenda.weekCount)
        assertEquals(2, agenda.costs.size)
        assertEquals(2, agenda.upcoming.size)
        assertEquals("bill", agenda.deadlines[day.plusDays(6)]?.single()?.id)
    }
}
