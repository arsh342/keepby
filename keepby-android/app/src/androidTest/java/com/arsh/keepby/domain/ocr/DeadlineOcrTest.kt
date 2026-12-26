package com.arsh.keepby.domain.ocr

import android.content.Context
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
