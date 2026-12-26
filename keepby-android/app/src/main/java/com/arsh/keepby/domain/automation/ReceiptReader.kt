package com.arsh.keepby.domain.automation

import android.net.Uri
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
        val ocrText = if (imported.mimeType.contains("pdf", ignoreCase = true)) {
            val bitmaps = pdfRasterizer.renderPages(File(imported.path), maxPages = 2)
            try {
                bitmaps.firstOrNull()?.let { firstPage ->
                    withContext(Dispatchers.IO) {
                        thumbPath = mediaStore.saveBitmapThumbnail(firstPage, imported.id)
                    }
                }
                buildString {
                    bitmaps.forEachIndexed { pageIndex, bmp ->
                        if (pageIndex > 0) append('\n')
                        append(ocrEngine.recognize(bmp))
                    }
                }
            } finally {
                bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            }
        } else {
            val bmp = withContext(Dispatchers.IO) {
                mediaStore.decodeBoundedBitmap(imported.path, maxSidePx = 1600)
            }
            if (bmp == null) throw java.io.IOException("Unreadable image")
            try {
                ocrEngine.recognize(bmp)
            } finally {
                bmp.recycle()
            }
        }

        val parsed = captureParser.parse(
            rawText = ocrText,
            locale = locale,
            capturedEpochMs = nowMs,
            defaultReturnDays = prefs.defaultReturnDays,
            defaultWarrantyMonths = prefs.defaultWarrantyMonths,
            retailerRules = rules,
        )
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
