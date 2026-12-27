package com.arsh.keepby.data.files

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.scale
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ImportFailure(val reason: String) : IOException(reason)

/**
 * Copies picked/shared images and PDFs immediately into app-private storage (filesDir/captures/)
 * so OS URI permission revocation never breaks saved proofs.
 */
class PrivateMediaStore(private val context: Context) {
    private val capturesDir: File
        get() = File(context.filesDir, "captures").apply { mkdirs() }

    private val thumbsDir: File
        get() = File(capturesDir, "thumbs").apply { mkdirs() }

    private val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    // Some document providers return application/octet-stream or no MIME type.
    private fun detectMimeType(file: File): String {
        val header = ByteArray(5)
        file.inputStream().use { it.read(header) }
        if (header.contentEquals("%PDF-".toByteArray())) return "application/pdf"
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        return bounds.outMimeType ?: throw ImportFailure("Choose a readable image or unlocked PDF.")
    }

    fun extensionForMime(mimeType: String): String = when {
        mimeType.contains("pdf", ignoreCase = true) -> "pdf"
        mimeType.contains("png", ignoreCase = true) -> "png"
        mimeType.contains("webp", ignoreCase = true) -> "webp"
        else -> "jpg"
    }

    suspend fun importUri(uri: Uri): ImportedMedia = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val pending = File(capturesDir, "$id.part")
        val mimeType: String
        val target: File
        val bytes = try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                pending.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > 64L * 1024 * 1024) throw ImportFailure("Choose a file up to 64 MB.")
                        output.write(buffer, 0, count)
                    }
                    if (total == 0L) throw ImportFailure("The file is empty.")
                    total
                }
            } ?: throw ImportFailure("Select the file again to grant access.")
            mimeType = detectMimeType(pending)
            target = File(capturesDir, "$id.${extensionForMime(mimeType)}")
            if (!pending.renameTo(target)) throw IOException("Could not store attachment")
            copied
        } catch (error: Exception) {
            pending.delete()
            throw error
        }

        val thumbPath = if (mimeType.startsWith("image/")) {
            generateImageThumbnail(target, id)
        } else {
            null
        }
        ImportedMedia(
            id = id,
            path = target.absolutePath,
            thumbnailPath = thumbPath,
            mimeType = mimeType,
            sizeBytes = bytes,
        )
    }

    suspend fun saveBitmapThumbnail(bitmap: Bitmap, captureId: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val maxSide = 320
                val scale = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
                val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
                val scaled = bitmap.scale(targetW, targetH)
                val outFile = File(thumbsDir, "${captureId}_thumb.jpg")
                outFile.outputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                if (scaled !== bitmap) scaled.recycle()
                outFile.absolutePath
            }.getOrNull()
        }

    fun decodeBoundedBitmap(path: String, maxSidePx: Int = 1280): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxSidePx || bounds.outHeight / sample > maxSidePx) {
            sample *= 2
        }
        return runCatching {
            val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            val orientation = try {
                androidx.exifinterface.media.ExifInterface(path).getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, 1)
            } catch (_: java.io.IOException) { 1 }
            val matrix = android.graphics.Matrix().apply {
                when (orientation) {
                    2 -> setScale(-1f, 1f)
                    3 -> setRotate(180f)
                    4 -> setScale(1f, -1f)
                    5 -> { setRotate(90f); postScale(-1f, 1f) }
                    6 -> setRotate(90f)
                    7 -> { setRotate(-90f); postScale(-1f, 1f) }
                    8 -> setRotate(-90f)
                }
            }
            if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                .also { if (it !== bitmap) bitmap.recycle() }
        }.getOrNull()
    }

    private fun generateImageThumbnail(source: File, id: String): String? = runCatching {
        val bmp = decodeBoundedBitmap(source.absolutePath, maxSidePx = 320) ?: return@runCatching null
        val outFile = File(thumbsDir, "${id}_thumb.jpg")
        outFile.outputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
        }
        bmp.recycle()
        outFile.absolutePath
    }.getOrNull()

    suspend fun deleteFile(path: String?): Long = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext 0L
        val file = File(path)
        if (file.parentFile != capturesDir && file.parentFile != thumbsDir) return@withContext 0L
        if (!file.isFile) return@withContext 0L
        val len = file.length()
        if (file.delete()) len else 0L
    }

    suspend fun exists(path: String?): Boolean = withContext(Dispatchers.IO) {
        !path.isNullOrBlank() && File(path).exists()
    }

    internal fun newRestoreFile(extension: String): File =
        File(if (extension == "thumb.jpg") thumbsDir else capturesDir, "${UUID.randomUUID()}.$extension")

    fun exportFile(fileName: String): File = File(exportsDir, fileName)
}

data class ImportedMedia(
    val id: String,
    val path: String,
    val thumbnailPath: String?,
    val mimeType: String,
    val sizeBytes: Long,
)
