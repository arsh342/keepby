package com.arsh.keepby.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Fts5
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "captures",
    indices = [
        Index(value = ["status", "expiry_epoch_ms"]),
        Index(value = ["category", "status"]),
        Index(value = ["created_at_epoch_ms"]),
    ],
)
data class CaptureEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "vendor") val vendor: String?,
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "ingest_source") val ingestSource: String,
    @ColumnInfo(name = "media_path") val mediaPath: String,
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String?,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "file_size_bytes") val fileSizeBytes: Long,
    @ColumnInfo(name = "ocr_text") val ocrText: String,
    @ColumnInfo(name = "order_id") val orderId: String?,
    @ColumnInfo(name = "serial_or_imei") val serialOrImei: String?,
    @ColumnInfo(name = "code_value") val codeValue: String?,
    @ColumnInfo(name = "detected_url") val detectedUrl: String?,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long?,
    @ColumnInfo(name = "currency_code") val currencyCode: String?,
    @ColumnInfo(name = "purchase_epoch_ms") val purchaseEpochMs: Long?,
    @ColumnInfo(name = "expiry_epoch_ms") val expiryEpochMs: Long?,
    @ColumnInfo(name = "repeat_unit") val repeatUnit: String? = null,
    @ColumnInfo(name = "repeat_interval") val repeatInterval: Int? = null,
    @ColumnInfo(name = "anchor_day") val anchorDay: Long? = null,
    @ColumnInfo(name = "lead_days") val leadDays: Int? = null,
    @ColumnInfo(name = "triage_after_ms") val triageAfterMs: Long? = null,
    @ColumnInfo(name = "event_start_epoch_ms") val eventStartEpochMs: Long?,
    @ColumnInfo(name = "confidence") val confidence: Float,
    @ColumnInfo(name = "reminder_stage_sent") val reminderStageSent: Int,
    @ColumnInfo(name = "calendar_exported") val calendarExported: Boolean,
    @ColumnInfo(name = "notes") val notes: String?,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long,
)

@Fts5(contentEntity = CaptureEntity::class)
@Entity(tableName = "captures_fts")
data class CaptureFtsEntity(
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "vendor") val vendor: String?,
    @ColumnInfo(name = "ocr_text") val ocrText: String,
    @ColumnInfo(name = "order_id") val orderId: String?,
    @ColumnInfo(name = "code_value") val codeValue: String?,
)

@Entity(tableName = "retailer_rules")
data class RetailerRuleEntity(
    @PrimaryKey val merchantKey: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    // Comma-joined alias list from retailers.json (see RetailerRuleAliases); '' for legacy rows.
    @ColumnInfo(name = "aliases", defaultValue = "") val aliases: String = "",
    @ColumnInfo(name = "return_days") val returnDays: Int,
    @ColumnInfo(name = "warranty_months") val warrantyMonths: Int,
    @ColumnInfo(name = "is_user_override") val isUserOverride: Boolean,
    @ColumnInfo(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long,
)

@Entity(tableName = "triage_log")
data class TriageLogEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0L,
    @ColumnInfo(name = "date_key") val dateKey: String, // ISO yyyy-MM-dd local
    @ColumnInfo(name = "items_reviewed") val itemsReviewed: Int,
    @ColumnInfo(name = "items_deleted") val itemsDeleted: Int,
    @ColumnInfo(name = "bytes_reclaimed") val bytesReclaimed: Long,
    @ColumnInfo(name = "completed_at_epoch_ms") val completedAtEpochMs: Long,
)
