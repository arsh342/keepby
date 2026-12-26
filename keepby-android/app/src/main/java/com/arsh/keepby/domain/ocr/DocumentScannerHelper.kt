package com.arsh.keepby.domain.ocr

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.IntentSender
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Wraps ML Kit Document Scanner (16.0.0) with proactive low-RAM check (>= 1.7 GB required).
 * Callers must fall back cleanly to Android Photo Picker / OpenDocument when unsupported.
 */
class DocumentScannerHelper(private val context: Context) {
    fun hasEnoughRamForScanner(): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.totalMem >= MIN_RAM_BYTES
    }

    suspend fun getStartScanIntentSender(activity: Activity): IntentSender {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(4)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE)
            .build()

        val scanner = GmsDocumentScanning.getClient(options)
        return suspendCancellableCoroutine { cont ->
            scanner.getStartScanIntent(activity)
                .addOnSuccessListener { sender ->
                    if (cont.isActive) cont.resume(sender)
                }
                .addOnFailureListener { error ->
                    if (cont.isActive) cont.resumeWithException(error)
                }
        }
    }

    companion object {
        private const val MIN_RAM_BYTES = 1_700_000_000L
    }
}
