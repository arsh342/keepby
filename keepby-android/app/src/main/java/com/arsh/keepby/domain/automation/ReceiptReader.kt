package com.arsh.keepby.domain.automation

import android.net.Uri
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.ParsedCaptureResult
import com.arsh.keepby.data.files.ImportFailure
import kotlinx.coroutines.CancellationException
import com.arsh.keepby.core.di.AppContainer
import com.arsh.keepby.core.model.CaptureDraft
import com.arsh.keepby.core.model.IngestSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

internal suspend fun AppContainer.readReceipt(uri: Uri, source: IngestSource): CaptureDraft {
    val prefs = prefsStore.snapshot()
    val rules = repository.retailerRuleHints()
    val nowMs = clock.nowEpochMs()
    val locale = Locale.getDefault()
    var path: String? = null
    var thumbPath: String? = null
    try {
        val imported = withContext(Dispatchers.IO) {
            mediaStore.importUri(uri).also {
                path = it.path
                thumbPath = it.thumbnailPath
            }
        }
        var incomplete = false
        suspend fun recognize(bitmap: android.graphics.Bitmap): String = try {
            ocrEngine.recognize(bitmap)
        } catch (error: Exception) {
            if (error is CancellationException || source == IngestSource.WATCHED_FOLDER) throw error
            incomplete = true
            ""
        }

        val ocrText = if (imported.mimeType.contains("pdf", ignoreCase = true)) {
            val bitmaps = try {
                pdfRasterizer.renderPages(File(imported.path), maxPages = 2).also { require(it.isNotEmpty()) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                throw ImportFailure("Choose an unlocked, readable PDF.")
            }
            try {
                bitmaps.firstOrNull()?.let { firstPage ->
                    withContext(Dispatchers.IO) {
                        thumbPath = mediaStore.saveBitmapThumbnail(firstPage, imported.id)
                    }
                }
                buildString {
                    bitmaps.forEachIndexed { pageIndex, bmp ->
                        if (pageIndex > 0) append('\n')
                        append(recognize(bmp))
                    }
                }
            } finally {
                bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            }
        } else {
            val bmp = withContext(Dispatchers.IO) {
                mediaStore.decodeBoundedBitmap(imported.path, maxSidePx = 1600)
            }
            if (bmp == null) throw ImportFailure("Couldn’t decode the image. Try a JPEG or PNG.")
            try {
                recognize(bmp)
            } finally {
                bmp.recycle()
            }
        }

        val parsed = if (incomplete || ocrText.isBlank()) manualReview() else try {
            captureParser.parse(
                rawText = ocrText,
                locale = locale,
                capturedEpochMs = nowMs,
                defaultReturnDays = prefs.defaultReturnDays,
                defaultWarrantyMonths = prefs.defaultWarrantyMonths,
                retailerRules = rules,
            )
        } catch (error: Exception) {
            if (error is CancellationException || source == IngestSource.WATCHED_FOLDER) throw error
            manualReview()
        }
        val rule = rules.firstOrNull { it.merchantKey == parsed.matchedRetailerKey }
        return CaptureDraft(
            warrantyMonths = rule?.warrantyMonths?.takeIf { it > 0 } ?: prefs.defaultWarrantyMonths,
            returnDays = rule?.returnDays ?: prefs.defaultReturnDays,
            id = imported.id,
            mediaPath = imported.path,
            thumbnailPath = thumbPath,
            mimeType = imported.mimeType,
            fileSizeBytes = imported.sizeBytes,
            ingestSource = source,
            ocrText = ocrText,
            parsed = parsed,
        )
    } catch (error: Exception) {
        withContext(NonCancellable) {
            mediaStore.deleteFile(path)
            mediaStore.deleteFile(thumbPath)
        }
        throw error
    }
}

// Preserve the attachment without inventing a deadline or enabling automatic saves.
private fun manualReview() = ParsedCaptureResult(
    category = CaptureCategory.RETURN_REFUND,
    confidence = 0f,
    title = "Receipt",
    vendor = null, orderId = null, serialOrImei = null, codeValue = null,
    amountMinor = null, currencyCode = null, purchaseEpochMs = null,
    expiryEpochMs = null, eventStartEpochMs = null, detectedUrl = null,
    warnings = listOf("Couldn’t read the details. Enter them manually."),
)
