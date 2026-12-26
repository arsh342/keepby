package com.arsh.keepby.widget

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureStatus
import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.domain.reminder.agendaFor
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetContentTest {
    @Test fun compactPanelsRoundTheShortAxis() {
        assertEquals(PanelShape.ROW, panelShape(360, 76))
        assertEquals(PanelShape.COLUMN, panelShape(76, 360))
        assertEquals(PanelShape.CARD, panelShape(360, 460))
        assertEquals(38f, panelRadius(360, 76))
        assertEquals(38f, panelRadius(76, 360))
        assertEquals(32f, panelRadius(360, 460))
    }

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

    @Test fun resizingAddsMetricsAndRowsAndRespectsFontScale() {
        val small = widgetLayout(180, 80, 1f, true)
        assertEquals(false, small.month)
        assertEquals(true, widgetLayout(375, 530, 1f, true).month)
        assertEquals(false, widgetLayout(375, 530, 1f, false).month)
        assertEquals(false, widgetLayout(375, 530, 2f, true).month)
        assertEquals(0, small.columns)
        assertEquals(false, small.week)
        assertEquals(3, widgetLayout(380, 190, 1f, true).shortcuts)
        assertEquals(4, widgetLayout(380, 360, 1f, true).columns)
        assertEquals(3, widgetLayout(380, 360, 1f, true).rows)
        assertEquals(1, widgetLayout(380, 360, 2f, true).shortcuts)
        val square = widgetLayout(180, 204, 1f, true)
        assertEquals(true, square.week)
        assertEquals(1, square.shortcuts)
        assertEquals(true, widgetLayout(180, 420, 1f, true).verticalWeek)
        assertEquals(true, widgetLayout(180, 420, 1f, false).verticalStats)
    }

    @Test fun lockRemovesAllCounts() {
        Topic.entries.forEach {
            assertEquals(WidgetContent("KeepBy", "Unlock to view"), agenda.content(it, true))
        }
    }
}
