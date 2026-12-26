package com.arsh.keepby.domain.reminder

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class DeadlinePolicyTest {
    private val day = 86_400_000L

    @Test fun pickerPreservesLocalDateAcrossDstAndTimeZones() {
        val date = LocalDate.of(2027, 3, 14)
        val picker = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        for (name in listOf("Asia/Kolkata", "America/Los_Angeles", "Pacific/Auckland")) {
            val zone = ZoneId.of(name)
            val local = date.atStartOfDay(zone).toInstant().toEpochMilli()
            assertEquals(local, DeadlinePolicy.localDay(picker, zone))
            assertEquals(picker, DeadlinePolicy.pickerDay(local, zone))
        }
    }

    @Test fun eventUsesStartAndCodesNeverGetReturnAlerts() {
        assertEquals(0, DeadlinePolicy.stage(CaptureCategory.TEMP_CODE, day, null, 0))
        assertEquals(0, DeadlinePolicy.stage(CaptureCategory.EVENT_TICKET, day * 3, day * 2, 0))
        assertEquals(AlertScheduler.STAGE_EVENT_24H,
            DeadlinePolicy.stage(CaptureCategory.EVENT_TICKET, day * 2, day, 0))
        assertEquals(0, DeadlinePolicy.stage(CaptureCategory.EVENT_TICKET, day * 2, day, day))
    }

    @Test fun statusAndStageFollowTheEditedDeadline() {
        val category = CaptureCategory.RETURN_REFUND
        assertEquals(CaptureStatus.EXPIRED, DeadlinePolicy.status(category, 0, 1))
        assertEquals(CaptureStatus.ACTIVE, DeadlinePolicy.status(category, 30 * day, 1))
        assertEquals(AlertScheduler.STAGE_RETURN_72H, DeadlinePolicy.stage(category, 3 * day, null, 0))
        assertEquals(AlertScheduler.STAGE_RETURN_24H, DeadlinePolicy.stage(category, day, null, 0))
        assertEquals(CaptureStatus.PROTECTED_WARRANTY,
            DeadlinePolicy.status(CaptureCategory.WARRANTY, 60 * day, 0))
    }
}
