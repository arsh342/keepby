package com.arsh.keepby.domain.reminder

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureStatus
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

object DeadlinePolicy {
    private const val DAY = 86_400_000L

    // Material pickers encode a day as UTC midnight. Stored dates use local midnight.
    fun pickerDay(localMs: Long?, zone: ZoneId = ZoneId.systemDefault()): Long? =
        localMs?.let { convertDay(it, zone, ZoneOffset.UTC) }

    fun localDay(pickerMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        convertDay(pickerMs, ZoneOffset.UTC, zone)

    fun moveManualDeadline(pickerMs: Long, eventStart: Long?, zone: ZoneId = ZoneId.systemDefault()): Long {
        val date = Instant.ofEpochMilli(pickerMs).atZone(ZoneOffset.UTC).toLocalDate()
        val time = eventStart?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }
        return manualDeadline(date, time, zone)
    }

    fun manualDeadline(date: java.time.LocalDate, eventTime: java.time.LocalTime?, zone: ZoneId): Long =
        if (eventTime != null) date.atTime(eventTime).atZone(zone).toInstant().toEpochMilli()
        else date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

    data class ImportDates(val expiry: Long, val eventStart: Long? = null)

    // Tickets remain available until the next local midnight, even on 23/25-hour days.
    fun importDates(date: java.time.LocalDate, category: CaptureCategory, zone: ZoneId = ZoneId.systemDefault()): ImportDates {
        if (category != CaptureCategory.EVENT_TICKET) return ImportDates(manualDeadline(date, null, zone))
        return ImportDates(
            date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            date.atStartOfDay(zone).toInstant().toEpochMilli(),
        )
    }

    fun pickedImportDates(pickerMs: Long, category: CaptureCategory) =
        importDates(Instant.ofEpochMilli(pickerMs).atZone(ZoneOffset.UTC).toLocalDate(), category)

    private fun convertDay(ms: Long, from: ZoneId, to: ZoneId) =
        Instant.ofEpochMilli(ms).atZone(from).toLocalDate().atStartOfDay(to).toInstant().toEpochMilli()

    fun status(category: CaptureCategory, expiry: Long?, now: Long): CaptureStatus {
        val warranty = category == CaptureCategory.WARRANTY
        val normal = if (warranty) CaptureStatus.PROTECTED_WARRANTY else CaptureStatus.ACTIVE
        val remaining = (expiry ?: return normal) - now
        return when {
            !warranty && remaining < -DAY -> CaptureStatus.PURGE_QUEUED
            remaining <= 0 -> CaptureStatus.EXPIRED
            remaining <= (if (warranty) 14 else 3) * DAY -> CaptureStatus.EXPIRING_SOON
            else -> normal
        }
    }

    // An imported ticket stays available after its start, but pre-event alerts must stop.
    fun alertDeadline(expiry: Long?, eventStart: Long?): Long? =
        expiry?.let { minOf(it, eventStart ?: it) }

    fun stage(category: CaptureCategory, expiry: Long, start: Long?, now: Long, warrantyLead: Int = 14): Int {
        val remaining = expiry - now
        if (remaining <= 0) return 0
        return when (category) {
            CaptureCategory.WARRANTY -> if (remaining <= warrantyLead * DAY) AlertScheduler.STAGE_WARRANTY else 0
            CaptureCategory.EVENT_TICKET ->
                if (start != null && start - now in 1L..DAY) AlertScheduler.STAGE_EVENT_24H else 0
            CaptureCategory.BILL, CaptureCategory.SUBSCRIPTION, CaptureCategory.COUPON,
            CaptureCategory.REMINDER, CaptureCategory.TEMP_CODE -> 0
            CaptureCategory.RETURN_REFUND -> when {
                remaining <= DAY -> AlertScheduler.STAGE_RETURN_24H
                remaining <= 3 * DAY -> AlertScheduler.STAGE_RETURN_72H
                else -> 0
            }
        }
    }
}
