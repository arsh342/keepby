package com.arsh.keepby.widget

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureStatus
import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.ui.home.agendaFor
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetContentTest {
    private val now = Instant.parse("2026-12-26T12:00:00Z").toEpochMilli()
    private fun item(category: CaptureCategory, day: Int) = CaptureSummary(
        "$category-$day", "Private", null, category, CaptureStatus.ACTIVE, null, null, null,
        now + day * 86_400_000L + 1, 0, now,
    )
    private val agenda = agendaFor(listOf(
        item(CaptureCategory.BILL, 0), item(CaptureCategory.RETURN_REFUND, 1),
        item(CaptureCategory.SUBSCRIPTION, 6), item(CaptureCategory.BILL, 7)
    ), now, ZoneOffset.UTC)

    @Test fun topicsUseTheCorrectWindowAndCategories() {
        assertEquals("3 due", agenda.content(Topic.WEEK, false).summary)
        assertEquals("1 due", agenda.content(Topic.TODAY, false).summary)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 1), agenda.content(Topic.PAYMENTS, false).counts)
    }

    @Test fun lockRemovesAllCounts() {
        Topic.entries.forEach {
            assertEquals(WidgetContent("KeepBy", "Unlock to view"), agenda.content(it, true))
        }
    }
}
