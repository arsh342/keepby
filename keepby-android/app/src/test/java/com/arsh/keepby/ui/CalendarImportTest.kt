package com.arsh.keepby.ui

import com.arsh.keepby.core.model.*
import com.arsh.keepby.domain.parser.CaptureParser
import com.arsh.keepby.domain.parser.DateExtractor
import com.arsh.keepby.domain.parser.MoneyExtractor
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import com.arsh.keepby.domain.reminder.RepeatSchedule
import com.arsh.keepby.domain.reminder.RepeatUnit
import com.arsh.keepby.ui.capture.*
import com.arsh.keepby.ui.home.calendarEntries
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.Locale

class CalendarImportTest {
    private val parser = CaptureParser(DateExtractor(), MoneyExtractor())
    private val zone = ZoneId.of("Asia/Kolkata")
    private val jan = LocalDate.of(2027, 1, 31)
    private fun end(date: LocalDate) = DeadlinePolicy.manualDeadline(date, null, zone)
    private fun draft(text: String): CaptureDraft {
        val parsed = parser.parse(text, Locale.UK, end(jan.minusDays(10)), zoneId = zone)
        return CaptureDraft("id", "path", null, "image/png", 100L, IngestSource.PHOTO_PICKER, text, parsed)
    }

    @Test fun recapSeparatesCurrenciesSkipsUndatedAndCountsRepeatsAcrossMonthEnds() {
        val bill = CaptureSummary("plan", "Plan", null, CaptureCategory.SUBSCRIPTION, CaptureStatus.ACTIVE,
            null, 100L, "INR", end(jan.plusMonths(2)), 0, end(jan), schedule = RepeatSchedule(jan, RepeatUnit.MONTH, 1))
        val other = bill.copy(id = "bill", category = CaptureCategory.BILL, schedule = null, expiryEpochMs = end(jan), currencyCode = "USD")
        val report = com.arsh.keepby.ui.home.Review(listOf(bill, other,
            other.copy(id = "missing", amountMinor = null),
            other.copy(id = "coupon", category = CaptureCategory.COUPON),
            other.copy(id = "later", expiryEpochMs = end(jan.plusMonths(2))),
            other.copy(id = "none", expiryEpochMs = null, createdAtEpochMs = end(jan.minusDays(1)))
        ), jan, jan.plusMonths(1), zone)
        assertEquals(mapOf("INR" to 200L, "USD" to 100L), report.totals)
        assertEquals(mapOf("INR" to 0L, "USD" to 100L), report.bills)
        assertEquals(1, report.missing)
        assertEquals(5, report.count)
        assertEquals(5, report.saved)
    }

    @Test fun importRequiresDateAndValidScheduleForEachDraft() {
        val bill = draft("Power bill\nAmount due INR 1100\nInvoice date 21/01/2027")
        val option = DeadlineOptions.forImport(bill)
        assertNull(bill.parsed.expiryEpochMs)
        assertFalse(CaptureReviewUiState(drafts = listOf(bill), options = mapOf("id" to option)).canSave)
        val dated = bill.copy(parsed = bill.parsed.copy(expiryEpochMs = end(jan)))
        val state = CaptureReviewUiState(drafts = listOf(dated), options = mapOf("id" to option))
        assertTrue(state.canSave)
        assertFalse(state.copy(options = mapOf("id" to option.copy(amount = "invalid"))).canSave)
        assertNull(dated.applyOptions(option, zone).schedule)
    }

    @Test fun discountLineDoesNotOverrideReceiptAndSplitCodeIsRecognized() {
        val receipt = draft("Order total INR 399\nCoupon applied\nReturn by 31 January 2027")
        assertEquals(CaptureCategory.RETURN_REFUND, receipt.parsed.category)
        val coupon = draft("Cafe coupon\nPromo code:\nSAVE-20\nValid through 31 January 2027")
        assertEquals("SAVE-20", coupon.parsed.codeValue)
        assertEquals(end(jan), coupon.parsed.expiryEpochMs)
    }

    @Test fun labelWinsOverInvoiceDateAndHigherAmount() {
        val bill = draft("Power bill\nInvoice 21/01/2027\nPrevious total ₹6000\nAmount due ₹1250\nPay by 31/01/2027")
        assertEquals(CaptureCategory.BILL, bill.parsed.category)
        assertEquals(end(jan), bill.parsed.expiryEpochMs)
        val options = DeadlineOptions.forImport(bill)
        assertEquals(125000L, options.minor)
        val edited = bill.applyOptions(options.copy(unit = RepeatUnit.MONTH, amount = "2250.50", lead = 7), zone)
        assertEquals(225050L, edited.parsed.amountMinor)
        assertEquals(7, edited.leadDays)
        assertEquals(jan, edited.schedule?.anchor)
    }

    @Test fun subscriptionKeepsCadenceAndChosenAnchor() {
        val capture = draft("Stream\nSubscription every 3 months\nRenews on 31 Jan 2027\nGBP 19.95")
        val options = DeadlineOptions.forImport(capture)
        val schedule = capture.applyOptions(options, zone).schedule
        assertEquals(RepeatSchedule(jan, RepeatUnit.MONTH, 3), schedule)
        assertEquals(jan.plusMonths(3), schedule?.onOrAfter(jan.plusDays(1)))
        assertNull(capture.applyOptions(options.copy(unit = null), zone).schedule)
    }

    @Test fun monthHonorsAnchorBoundariesAndTicketStart() {
        val item = CaptureSummary("item", "Plan", null, CaptureCategory.SUBSCRIPTION, CaptureStatus.ACTIVE, null,
            100L, "USD", end(jan.plusMonths(2)), 0, 0, schedule = RepeatSchedule(jan, RepeatUnit.MONTH, 1))
        val ticket = item.copy(id = "ticket", category = CaptureCategory.EVENT_TICKET, schedule = null,
            eventStartEpochMs = end(jan.plusMonths(1)) - 1000, expiryEpochMs = end(jan.plusMonths(1)) + 1)
        val missing = item.copy(id = "none", schedule = null, expiryEpochMs = null)
        val rows = listOf(item, ticket, missing)
        assertTrue(calendarEntries(rows, YearMonth.of(2026, 12), zone).isEmpty())
        val feb = calendarEntries(rows, YearMonth.of(2027, 2), zone)
        assertEquals(listOf("ticket", "item"), feb[jan.plusMonths(1)]?.map { it.id })
        assertEquals(setOf(jan.plusMonths(2)), calendarEntries(rows, YearMonth.of(2027, 3), zone).keys)
        assertEquals(29, calendarEntries(listOf(item.copy(schedule = RepeatSchedule(jan, RepeatUnit.DAY, 1))),
            YearMonth.of(2028, 2), zone).size)
    }
}
