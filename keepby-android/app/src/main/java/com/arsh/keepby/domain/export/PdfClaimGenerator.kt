package com.arsh.keepby.domain.export

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.toArgb
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.ui.theme.KeepByColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Generates styled multi-page A4 Warranty / Refund Claim PDF dossiers on-device.
 * Uses android.graphics.pdf.PdfDocument (zero third-party PDF binary bloat).
 */
class PdfClaimGenerator(@Suppress("UnusedPrivateProperty") private val context: Context) {
    suspend fun generate(entity: CaptureEntity, outputFile: File): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val pageW = 595
            val pageH = 842
            val margin = 44f
            var pageIndex = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex).create())
            var canvas = page.canvas

            // Paper documents always use the light Ledger palette; tokens live in ui/theme/Theme.kt.
            val accentPaint = Paint().apply { color = KeepByColors.PrimaryLight.toArgb() }
            val mutedPaint = Paint().apply { color = KeepByColors.OnSurfaceVariantLight.toArgb(); textSize = 9.5f; isAntiAlias = true }
            val titlePaint = Paint().apply { color = KeepByColors.OnSurfaceLight.toArgb(); textSize = 18f; isFakeBoldText = true; isAntiAlias = true }
            val sectionPaint = Paint().apply { color = KeepByColors.PrimaryLight.toArgb(); textSize = 11.5f; isFakeBoldText = true; isAntiAlias = true }
            val labelPaint = Paint().apply { color = KeepByColors.OnSurfaceVariantLight.toArgb(); textSize = 10f; isFakeBoldText = true; isAntiAlias = true }
            val bodyPaint = Paint().apply { color = KeepByColors.OnSurfaceLight.toArgb(); textSize = 10f; isAntiAlias = true }
            val linePaint = Paint().apply { color = KeepByColors.OutlineLight.toArgb(); strokeWidth = 1f }

            // Header bar
            canvas.drawRect(0f, 0f, pageW.toFloat(), 8f, accentPaint)
            var y = 46f
            canvas.drawText("KeepBy Proof & Claim Dossier", margin, y, titlePaint)
            y += 16f
            canvas.drawText("Generated on device • No cloud upload", margin, y, mutedPaint)
            y += 14f
            canvas.drawLine(margin, y, pageW - margin, y, linePaint)
            y += 22f

            val amountLabel = if (entity.amountMinor != null && entity.currencyCode != null) {
                Formatters.formatMinorCurrency(entity.amountMinor, entity.currencyCode)
            } else "N/A"
            val purchaseLabel = entity.purchaseEpochMs?.let { Formatters.formatShortDate(it) } ?: "N/A"
            val expiryLabel = entity.expiryEpochMs?.let { Formatters.formatShortDate(it) } ?: "N/A"

            val rows = listOf(
                "Title" to entity.title,
                "Category" to entity.category,
                "Vendor" to (entity.vendor ?: "Unknown"),
                "Amount" to amountLabel,
                "Order / Invoice ID" to (entity.orderId ?: "N/A"),
                "Serial / IMEI" to (entity.serialOrImei ?: "N/A"),
                "Purchase Date" to purchaseLabel,
                "Deadline / Warranty End" to expiryLabel,
            )

            canvas.drawText("Summary", margin, y, sectionPaint)
            y += 18f
            for ((k, v) in rows) {
                canvas.drawText(k, margin, y, labelPaint)
                canvas.drawText(v.take(62), margin + 155f, y, bodyPaint)
                y += 16f
            }

            if (!entity.notes.isNullOrBlank()) {
                y += 8f
                canvas.drawText("Notes", margin, y, sectionPaint)
                y += 16f
                wrapText(entity.notes, 84).forEach { ln ->
                    canvas.drawText(ln, margin, y, bodyPaint)
                    y += 13f
                }
            }

            // Embed receipt image if present
            if (entity.mimeType.startsWith("image/")) {
                val bmp = runCatching { decodeForPdf(entity.mediaPath) }.getOrNull()
                if (bmp != null) {
                    y += 14f
                    val availableH = pageH - margin - y - 20f
                    if (availableH < 180f) {
                        doc.finishPage(page)
                        pageIndex += 1
                        page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex).create())
                        canvas = page.canvas
                        y = 48f
                    }
                    canvas.drawText("Attached Proof", margin, y, sectionPaint)
                    y += 10f
                    val maxW = pageW - 2 * margin
                    val maxH = (pageH - margin - y - 16f).coerceAtLeast(120f)
                    val scale = minOf(maxW / bmp.width.toFloat(), maxH / bmp.height.toFloat(), 1.5f)
                    val drawW = (bmp.width * scale).toInt()
                    val drawH = (bmp.height * scale).toInt()
                    val dest = Rect(margin.toInt(), y.toInt(), (margin + drawW).toInt(), (y + drawH).toInt())
                    canvas.drawBitmap(bmp, null, dest, null)
                    bmp.recycle()
                    y += drawH + 18f
                }
            }

            // Start new page for OCR transcript if remaining space is small
            if (y > pageH - 180f) {
                doc.finishPage(page)
                pageIndex += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex).create())
                canvas = page.canvas
                y = 48f
            } else {
                canvas.drawLine(margin, y, pageW - margin, y, linePaint)
                y += 18f
            }

            canvas.drawText("Extracted OCR Transcript", margin, y, sectionPaint)
            y += 16f
            val wrappedLines = entity.ocrText.lineSequence().flatMap { wrapText(it, 84).asSequence() }.toList()
            for (line in wrappedLines) {
                if (y > pageH - 48f) {
                    doc.finishPage(page)
                    pageIndex += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex).create())
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(line, margin, y, bodyPaint)
                y += 13f
            }

            doc.finishPage(page)
            outputFile.parentFile?.mkdirs()
            outputFile.outputStream().use { doc.writeTo(it) }
            outputFile
        } finally {
            doc.close()
        }
    }

    private fun decodeForPdf(path: String) = run {
        val file = File(path)
        if (!file.exists()) return@run null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@run null
        var sample = 1
        while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1600) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun wrapText(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val out = mutableListOf<String>()
        var remaining = text.trim()
        while (remaining.length > maxChars) {
            val splitAt = remaining.lastIndexOf(' ', maxChars).takeIf { it > 20 } ?: maxChars
            out += remaining.substring(0, splitAt).trim()
            remaining = remaining.substring(splitAt).trim()
        }
        if (remaining.isNotEmpty()) out += remaining
        return out
    }
}
