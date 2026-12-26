package com.arsh.keepby.core.util

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureStatus
import com.arsh.keepby.core.model.UrgencyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class FormattersTest {
    private val dayMs = 86_400_000L
    private val now = 1_798_070_400_000L // 2026-12-24 UTC approx

    @Test
    fun urgencyLevelsMatchDesignSpec() {
        assertEquals(
            UrgencyLevel.EXPIRED,
            Formatters.urgencyLevel(now - 3_600_000L, now, CaptureCategory.RETURN_REFUND, CaptureStatus.ACTIVE),
        )
        assertEquals(
            UrgencyLevel.URGENT,
            Formatters.urgencyLevel(now + dayMs, now, CaptureCategory.RETURN_REFUND, CaptureStatus.ACTIVE),
        )
        assertEquals(
            UrgencyLevel.SOON,
            Formatters.urgencyLevel(now + 5 * dayMs, now, CaptureCategory.RETURN_REFUND, CaptureStatus.ACTIVE),
        )
        assertEquals(
            UrgencyLevel.SAFE,
            Formatters.urgencyLevel(now + 20 * dayMs, now, CaptureCategory.RETURN_REFUND, CaptureStatus.ACTIVE),
        )
        assertEquals(
            UrgencyLevel.PROTECTED,
            Formatters.urgencyLevel(now + 180 * dayMs, now, CaptureCategory.WARRANTY, CaptureStatus.PROTECTED_WARRANTY),
        )
        assertEquals(
            UrgencyLevel.SOON,
            Formatters.urgencyLevel(now + 10 * dayMs, now, CaptureCategory.WARRANTY, CaptureStatus.PROTECTED_WARRANTY),
        )
    }

    @Test
    fun formatCountdownReturnsClearLabels() {
        assertEquals(
            "Expired",
            Formatters.formatCountdown(now - 2 * dayMs, now, CaptureCategory.RETURN_REFUND, CaptureStatus.EXPIRED, ZoneOffset.UTC),
        )
        assertEquals(
            "1d left",
            Formatters.formatCountdown(now + dayMs, now, CaptureCategory.RETURN_REFUND, CaptureStatus.EXPIRING_SOON, ZoneOffset.UTC),
        )
        assertEquals(
            "180d left",
            Formatters.formatCountdown(now + 180 * dayMs, now, CaptureCategory.WARRANTY, CaptureStatus.PROTECTED_WARRANTY, ZoneOffset.UTC),
        )
    }

    @Test
    fun isYesterdayChecksCalendarDelta() {
        assertTrue(Formatters.isYesterday("2026-12-23", "2026-12-24"))
        assertFalse(Formatters.isYesterday("2026-12-22", "2026-12-24"))
        assertFalse(Formatters.isYesterday(null, "2026-12-24"))
    }
}
