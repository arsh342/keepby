package com.arsh.keepby.domain.ocr

import android.content.Context
import com.arsh.keepby.domain.automation.readReceipt
import com.arsh.keepby.domain.automation.canAutomate
import com.arsh.keepby.core.model.IngestSource
import android.graphics.pdf.PdfDocument

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.domain.parser.CaptureParser
import com.arsh.keepby.domain.parser.DateExtractor
import com.arsh.keepby.domain.parser.MoneyExtractor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class DeadlineOcrTest {
    private fun contentUri(app: Context, file: java.io.File) =
        androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)

    @Test fun cameraUriKeepsBothRecognizedAndBlankPhotos() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<com.arsh.keepby.KeepByApp>()
        val dir = java.io.File(app.cacheDir, "scan").apply { mkdirs() }
        val file = java.io.File.createTempFile("receipt-", ".jpg", dir)
        try {
            for (label in listOf("Electricity bill", "")) {
                val image = Bitmap.createBitmap(960, 480, Bitmap.Config.ARGB_8888)
                image.eraseColor(Color.WHITE)
                Canvas(image).drawText(label, 40f, 140f, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 60f })
                app.contentResolver.openOutputStream(contentUri(app, file), "wt")!!.use {
                    image.compress(Bitmap.CompressFormat.JPEG, 95, it)
                }
                image.recycle()
                val draft = app.container.readReceipt(contentUri(app, file), IngestSource.PHOTO_PICKER)
                try {
                    assertEquals("image/jpeg", draft.mimeType)
                    org.junit.Assert.assertArrayEquals(file.readBytes(), java.io.File(draft.mediaPath).readBytes())
                    if (label.isBlank()) {
                        assertEquals(null, draft.parsed.expiryEpochMs)
                        assertEquals(false, draft.parsed.verifiedDeadline)
                        org.junit.Assert.assertTrue(draft.parsed.warnings.isNotEmpty())
                    } else {
                        org.junit.Assert.assertTrue(draft.ocrText, draft.ocrText.contains(label))
                    }
                } finally {
                    app.container.mediaStore.deleteFile(draft.mediaPath)
                    app.container.mediaStore.deleteFile(draft.thumbnailPath)
                }
            }
        } finally { file.delete() }
    }

    @Test fun watchedPdfReadsSecondPageAndKeepsOriginal() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<com.arsh.keepby.KeepByApp>()
        val dir = java.io.File(app.cacheDir, "exports").apply { mkdirs() }
        val file = java.io.File.createTempFile("sample-bill", ".bin", dir)
        val future = LocalDate.now().year + 1
        try {
            val pdf = PdfDocument()
            try {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 32f }
                listOf("Electricity bill", "Payment due 31 January $future").forEachIndexed { i, text ->
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(720, 400, i + 1).create())
                    page.canvas.drawText(text, 32f, 100f, paint)
                    pdf.finishPage(page)
                }
                file.outputStream().use { pdf.writeTo(it) }
            } finally { pdf.close() }
            val draft = app.container.readReceipt(contentUri(app, file), IngestSource.WATCHED_FOLDER)
            try {
                assertEquals(CaptureCategory.BILL, draft.parsed.category)
                org.junit.Assert.assertTrue(draft.ocrText, draft.parsed.canAutomate(System.currentTimeMillis()))
            } finally {
                app.container.mediaStore.deleteFile(draft.mediaPath)
                app.container.mediaStore.deleteFile(draft.thumbnailPath)
            }
            org.junit.Assert.assertTrue(file.exists())
        } finally {
            file.delete()
        }
    }

    @Test fun emptyAndUnreadableFilesDoNotLeaveCopiesOrRemoveSource() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<com.arsh.keepby.KeepByApp>()
        val file = java.io.File.createTempFile("invalid-image", ".jpg", app.cacheDir)
        val vault = java.io.File(app.filesDir, "captures")
        fun copies() = vault.walkTopDown().filter { it.isFile }.map { it.path }.toSet()
        val before = copies()
        try {
            for (bytes in listOf(byteArrayOf(), byteArrayOf(1, 2, 3))) {
                file.writeBytes(bytes)
                val result = runCatching {
                    app.container.readReceipt(android.net.Uri.fromFile(file), IngestSource.WATCHED_FOLDER)
                }
                org.junit.Assert.assertTrue(result.isFailure)
                assertEquals(before, copies())
                assertEquals(0L, app.container.mediaStore.deleteFile(file.path))
                org.junit.Assert.assertTrue(file.exists())
            }
        } finally {
            file.delete()
        }
    }

    @Test fun rotatedJpegIsUprightBeforeRecognition() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = java.io.File.createTempFile("rotation", ".jpg", context.cacheDir)
        try {
            val image = Bitmap.createBitmap(100, 220, Bitmap.Config.ARGB_8888)
            file.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            image.recycle()
            androidx.exifinterface.media.ExifInterface(file.path).apply {
                setAttribute("Orientation", "6")
                saveAttributes()
            }
            val upright = requireNotNull(com.arsh.keepby.data.files.PrivateMediaStore(context).decodeBoundedBitmap(file.path))
            assertEquals(220, upright.width)
            assertEquals(100, upright.height)
            upright.recycle()
        } finally {
            file.delete()
        }
    }

    @Test fun recognizesDeadlineScreenshots() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = MlKitOcrEngine(context)
        val parser = CaptureParser(DateExtractor(), MoneyExtractor())
        val samples = mapOf(
            CaptureCategory.BILL to listOf("Electricity bill", "Amount due INR 1250", "Pay by 31 January 2027"),
            CaptureCategory.COUPON to listOf("Weekend coupon", "Code: SAVE25", "Valid until 31 January 2027"),
            CaptureCategory.SUBSCRIPTION to listOf("Monthly subscription", "Renews on 31 January 2027", "Next charge USD 14.95"),
        )
        try {
            for ((category, lines) in samples) {
                val image = Bitmap.createBitmap(1280, 600, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(image)
                canvas.drawColor(Color.WHITE)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 56f }
                lines.forEachIndexed { i, line -> canvas.drawText(line, 64f, 110f + i * 100f, paint) }
                val text = try { engine.recognize(image) } finally { image.recycle() }
                val parsed = parser.parse(text, Locale.UK, 0L, zoneId = ZoneOffset.UTC)
                assertEquals(text, category, parsed.category)
                assertEquals(text, LocalDate.of(2027, 2, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() - 1, parsed.expiryEpochMs)
                if (category == CaptureCategory.COUPON) assertEquals(text, "SAVE25", parsed.codeValue)
            }
        } finally {
            engine.close()
        }
    }
}
