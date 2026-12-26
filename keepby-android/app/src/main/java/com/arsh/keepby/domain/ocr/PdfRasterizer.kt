package com.arsh.keepby.domain.ocr

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Rasterizes page 1-2 of imported PDF invoices using Android framework PdfRenderer
 * so PDFs share the exact same ML Kit OCR pipeline as screenshots and camera scans.
 */
class PdfRasterizer(@Suppress("UnusedPrivateProperty") private val context: Context) {
    suspend fun renderPages(pdfFile: File, maxPages: Int = 2, maxWidthPx: Int = 1600): List<Bitmap> =
        withContext(Dispatchers.IO) {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    buildList(count) {
                        for (index in 0 until count) {
                            renderer.openPage(index).use { page ->
                                val scale = (maxWidthPx.toFloat() / maxOf(page.width, page.height, 1)).coerceAtMost(2f)
                                val w = (page.width * scale).toInt().coerceAtLeast(1)
                                val h = (page.height * scale).toInt().coerceAtLeast(1)
                                val bmp = createBitmap(w, h)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                add(bmp)
                            }
                        }
                    }
                }
            }
        }
}
