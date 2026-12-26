package com.arsh.keepby.core.model

enum class CaptureCategory(val displayLabel: String) {
    RETURN_REFUND("Return"),
    WARRANTY("Warranty"),
    EVENT_TICKET("Event"),
    TEMP_CODE("Temp Code"),
    BILL("Bill"),
    SUBSCRIPTION("Subscription"),
    COUPON("Coupon"),
    REMINDER("Reminder");

    val tracksCost get() = this == BILL || this == SUBSCRIPTION
    val canRepeat get() = tracksCost || this == REMINDER
    val customAlert get() = canRepeat || this == COUPON
    val acceptsCode get() = this == TEMP_CODE || this == COUPON
}

enum class CaptureStatus {
    DRAFT,
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED,
    PURGE_QUEUED,
    PROTECTED_WARRANTY,
    DELETED,
}

enum class UrgencyLevel {
    EXPIRED,
    URGENT,
    SOON,
    SAFE,
    PROTECTED,
}

enum class IngestSource {
    WATCHED_FOLDER,
    SHARE_SHEET,
    DOC_SCANNER,
    PHOTO_PICKER,
    PDF_IMPORT,
    MANUAL,
}

enum class RewardPlacement(val title: String, val description: String) {
    CLAIM_PDF_EXPORT(
        title = "Export Claim PDF",
        description = "Watch a short video to export a summary, OCR text and any receipt image. Imported PDF pages are not attached.",
    ),
    BULK_BATCH_IMPORT(
        title = "Unlock Bulk Scan",
        description = "Free imports parse up to 5 items per sweep. Watch a short video to process this full batch.",
    ),
    CUSTOM_RETAILER_RULE(
        title = "Add Custom Store Rule",
        description = "You've used your 2 free custom store rules. Watch a short video to add another rule.",
    ),
    STREAK_RECOVERY(
        title = "Restore Daily Streak",
        description = "Watch a short video to restore your previous triage streak and keep your run going.",
    ),
}

data class ParsedCaptureResult(
    val category: CaptureCategory,
    val confidence: Float,
    val vendor: String?,
    val title: String,
    val orderId: String?,
    val serialOrImei: String?,
    val codeValue: String?,
    val amountMinor: Long?,
    val currencyCode: String?,
    val purchaseEpochMs: Long?,
    val expiryEpochMs: Long?,
    val eventStartEpochMs: Long?,
    val detectedUrl: String?,
    val matchedRetailerKey: String? = null,
    val warnings: List<String> = emptyList(),
    val deadlineHint: String? = null,
    val verifiedDeadline: Boolean = false,
)

data class CaptureDraft(
    val id: String,
    val mediaPath: String,
    val thumbnailPath: String?,
    val mimeType: String,
    val fileSizeBytes: Long,
    val ingestSource: IngestSource,
    val ocrText: String,
    val parsed: ParsedCaptureResult,
    val warrantyMonths: Int = 12,
    val returnDays: Int = 14,
    val manualDeadline: Boolean = false,
    val schedule: com.arsh.keepby.domain.reminder.RepeatSchedule? = null,
    val leadDays: Int? = null,
)

data class CaptureSummary(
    val id: String,
    val title: String,
    val vendor: String?,
    val category: CaptureCategory,
    val status: CaptureStatus,
    val thumbnailPath: String?,
    val amountMinor: Long?,
    val currencyCode: String?,
    val expiryEpochMs: Long?,
    val fileSizeBytes: Long,
    val createdAtEpochMs: Long,
    val eventStartEpochMs: Long? = null,
    val schedule: com.arsh.keepby.domain.reminder.RepeatSchedule? = null,
)
