package com.arsh.keepby.domain.automation

import com.arsh.keepby.core.model.CaptureDraft
import com.arsh.keepby.data.db.CaptureEntity
import java.util.Locale
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Compare original import evidence. A match is advisory, never a deletion instruction. */
internal class DuplicateIndex(records: List<CaptureEntity>) {
    private val saved = mutableMapOf<String, String>()

    private val originals = records.filter { it.fileSizeBytes > 0 }.groupBy(
        keySelector = { it.fileSizeBytes }, valueTransform = { it.mediaPath to it.title },
    )
    private val fingerprints = mutableMapOf<String, String>()

    // Only read saved originals if their length matches an incoming attachment.
    suspend fun compareFiles(drafts: List<CaptureDraft>) = withContext(Dispatchers.IO) {
        for ((size, group) in drafts.groupBy { it.fileSizeBytes }) {
            val candidates = originals[size].orEmpty()
            if (size <= 0 || (candidates.isEmpty() && group.size == 1)) continue
            for ((path, title) in candidates) fingerprint(path)?.let { saved[it] = title }
            for (draft in group) fingerprint(draft.mediaPath)?.let { fingerprints[draft.id] = it }
        }
    }

    private fun fingerprint(path: String): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        File(path).inputStream().use { input ->
            val bytes = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(bytes)
                if (read < 0) break
                digest.update(bytes, 0, read)
            }
        }
        "file/" + digest.digest().contentToString()
    } catch (_: IOException) { null }

    init {
        records.forEach { row ->
            keys(row.vendor, row.orderId, row.ocrText).forEach { saved[it] = row.title }
        }
    }

    fun warnings(drafts: List<CaptureDraft>): Map<String, String> = buildMap {
        val seen = mutableSetOf<String>()
        for (draft in drafts) {
            val keys = keys(draft.parsed.vendor, draft.parsed.orderId, draft.ocrText) + listOfNotNull(fingerprints[draft.id])
            val title = keys.firstNotNullOfOrNull(saved::get)
            if (title != null) put(draft.id, "Already in Vault? “${title.take(60)}” looks similar.")
            else if (keys.any { it in seen }) put(draft.id, "This looks like an earlier item in this import.")
            seen.addAll(keys)
        }
    }

    private fun keys(vendor: String?, order: String?, text: String) = buildList {
        if (!vendor.isNullOrBlank() && !order.isNullOrBlank()) {
            add("order/" + vendor.trim().lowercase(Locale.ROOT) + "/" + order.trim().uppercase(Locale.ROOT))
        }
        val compact = text.filterNot(Char::isWhitespace).lowercase(Locale.ROOT)
        if (compact.length >= 32 && compact.any(Char::isDigit)) add("text/" + MessageDigest.getInstance("SHA-256").digest(compact.toByteArray()).contentToString())
    }
}
