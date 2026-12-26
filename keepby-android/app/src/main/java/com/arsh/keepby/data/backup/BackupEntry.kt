package com.arsh.keepby.data.backup

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.IngestSource
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.data.db.schedule
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import kotlinx.serialization.Serializable
import java.io.File
import java.util.UUID

// Stable v1 wire format. Never accept a filesystem path from an archive.
@Serializable
internal data class BackupEntry(
    val id: String,
    val title: String,
    val vendor: String?,
    val category: String,
    val ingestSource: String,
    val mimeType: String,
    val ocrText: String,
    val orderId: String?,
    val serialOrImei: String?,
    val codeValue: String?,
    val detectedUrl: String?,
    val amountMinor: Long?,
    val currencyCode: String?,
    val purchaseEpochMs: Long?,
    val expiryEpochMs: Long?,
    val repeatUnit: String?,
    val repeatInterval: Int?,
    val anchorDay: Long?,
    val leadDays: Int?,
    val triageAfterMs: Long?,
    val eventStartEpochMs: Long?,
    val confidence: Float,
    val reminderStageSent: Int,
    val calendarExported: Boolean,
    val notes: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    fun validate() {
        require(UUID.fromString(id).toString() == id)
        val type = CaptureCategory.valueOf(category)
        IngestSource.valueOf(ingestSource)
        require(mimeType.length in 1..128)
        require(leadDays == null || leadDays in -1..365)
        require(repeatUnit == null || (type.canRepeat && (repeatInterval ?: 0) in 1..365 && anchorDay != null))
        require(anchorDay == null || anchorDay in -1000000L..1000000L)
        require(currencyCode == null || currencyCode.matches(Regex("[A-Z]{3}")))
    }

    fun entity(media: File?, thumbnail: File?, now: Long) = CaptureEntity(
        mediaPath = media?.absolutePath.orEmpty(),
        thumbnailPath = thumbnail?.absolutePath,
        fileSizeBytes = media?.length() ?: 0L,
        status = DeadlinePolicy.status(CaptureCategory.valueOf(category), expiryEpochMs, now).name,
        id = id,
        title = title,
        vendor = vendor,
        category = category,
        ingestSource = ingestSource,
        mimeType = mimeType,
        ocrText = ocrText,
        orderId = orderId,
        serialOrImei = serialOrImei,
        codeValue = codeValue,
        detectedUrl = detectedUrl,
        amountMinor = amountMinor,
        currencyCode = currencyCode,
        purchaseEpochMs = purchaseEpochMs,
        expiryEpochMs = expiryEpochMs,
        repeatUnit = repeatUnit,
        repeatInterval = repeatInterval,
        anchorDay = anchorDay,
        leadDays = leadDays,
        triageAfterMs = triageAfterMs,
        eventStartEpochMs = eventStartEpochMs,
        confidence = confidence,
        reminderStageSent = reminderStageSent,
        calendarExported = calendarExported,
        notes = notes,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    ).also { require(repeatUnit == null || it.schedule() != null) }
}

internal fun CaptureEntity.backupEntry() = BackupEntry(
    id = id,
    title = title,
    vendor = vendor,
    category = category,
    ingestSource = ingestSource,
    mimeType = mimeType,
    ocrText = ocrText,
    orderId = orderId,
    serialOrImei = serialOrImei,
    codeValue = codeValue,
    detectedUrl = detectedUrl,
    amountMinor = amountMinor,
    currencyCode = currencyCode,
    purchaseEpochMs = purchaseEpochMs,
    expiryEpochMs = expiryEpochMs,
    repeatUnit = repeatUnit,
    repeatInterval = repeatInterval,
    anchorDay = anchorDay,
    leadDays = leadDays,
    triageAfterMs = triageAfterMs,
    eventStartEpochMs = eventStartEpochMs,
    confidence = confidence,
    reminderStageSent = reminderStageSent,
    calendarExported = calendarExported,
    notes = notes,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)
