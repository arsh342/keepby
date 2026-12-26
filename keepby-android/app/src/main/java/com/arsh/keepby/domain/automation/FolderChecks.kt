package com.arsh.keepby.domain.automation

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.work.*
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.core.di.AppContainer
import com.arsh.keepby.core.model.IngestSource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.TimeUnit

// Give a failed import one more pass. Fresh files take priority over retries.
internal class FolderBatch(keys: Set<String>, previous: Set<String>, failed: Set<String>) {
    val seen = previous.intersect(keys).toMutableSet()
    val retry = failed.intersect(keys - seen).toMutableSet()
    val pending = ((keys - seen - retry) + retry).take(10)

    fun record(key: String, success: Boolean) {
        if (retry.remove(key) || success) seen.add(key) else retry.add(key)
    }
}

internal class FolderChecks(private val app: AppContainer, private val store: DataStore<Preferences>) {
    private val resolver = app.appContext.contentResolver
    private val work get() = WorkManager.getInstance(app.appContext)
    private val lock = Mutex()

    // Only direct children of the selected tree. Store opaque change tokens, never OCR or filenames.
    private fun files(tree: Uri): Map<String, Uri> = buildMap {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
        checkNotNull(resolver.query(children, projection, null, null, null)).use { cursor ->
            check(!cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING))
            while (cursor.moveToNext()) {
                val type = cursor.getString(1) ?: continue
                if (type != "application/pdf" && !type.startsWith("image/")) continue
                if (!cursor.isNull(2) && cursor.getLong(2) !in 1L..67_108_864L) continue
                val id = cursor.getString(0) ?: continue
                val token = "$id/${cursor.getLong(2)}/${cursor.getLong(3)}"
                put(UUID.nameUUIDFromBytes(token.toByteArray()).toString(), DocumentsContract.buildDocumentUriUsingTree(tree, id))
            }
        }
    }

    private val selection = Mutex()

    suspend fun select(uri: Uri?) = withContext(Dispatchers.IO + NonCancellable) {
        selection.withLock { changeFolder(uri) }
    }

    private suspend fun changeFolder(uri: Uri?) {
        val previous = store.data.first()[Options.folder]
        val flag = Intent.FLAG_GRANT_READ_URI_PERMISSION
        if (uri != null && previous != null) return
        if (uri == null) {
            store.edit { it.remove(Options.folder); it.remove(Options.seen); it.remove(Options.retry); it.remove(Options.status) }
            work.cancelUniqueWork("folder-check")
            work.cancelUniqueWork("folder-now")
            if (previous != null) try {
                resolver.releasePersistableUriPermission(previous.toUri(), flag)
            } catch (_: SecurityException) { /* Already revoked in Android settings. */ }
        } else {
            try {
                val baseline = files(uri).keys.toSet()
                resolver.takePersistableUriPermission(uri, flag)
                store.edit {
                    it[Options.folder] = uri.toString()
                    it.remove(Options.retry)
                    it[Options.seen] = baseline
                    it[Options.status] = "Watching for new files"
                }
                work.enqueueUniquePeriodicWork("folder-check", ExistingPeriodicWorkPolicy.UPDATE,
                    PeriodicWorkRequestBuilder<FolderWorker>(15, TimeUnit.MINUTES).build()).result.get()
            } catch (_: Exception) {
                try {
                    resolver.releasePersistableUriPermission(uri, flag)
                } catch (_: SecurityException) { /* No grant was persisted. */ }
                store.edit {
                    it.remove(Options.folder)
                    it.remove(Options.seen)
                    it[Options.status] = "Couldn’t watch this folder. Choose a local folder."
                }
            }
        }
    }

    fun checkNow() {
        work.enqueueUniqueWork("folder-now", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<FolderWorker>().build())
    }

    suspend fun scan() = lock.withLock {
        val prefs = store.data.first()
        val folder = prefs[Options.folder] ?: return@withLock
        suspend fun report(message: String) {
            store.edit { if (it[Options.folder] == folder) it[Options.status] = message }
        }
        val files = try { files(folder.toUri()) } catch (_: Exception) {
            report("Folder unavailable. Check access or choose it again.")
            return@withLock
        }
        val batch = FolderBatch(files.keys, prefs[Options.seen].orEmpty(), prefs[Options.retry].orEmpty())
        val pending = batch.pending
        if (pending.isEmpty()) {
            report("Up to date · No new files")
            return@withLock
        }
        report("Checking ${pending.size} files…")
        var saved = 0
        for (key in pending) {
            currentCoroutineContext().ensureActive()
            if (store.data.first()[Options.folder] != folder) return@withLock
            val success = try {
                val draft = app.readReceipt(files.getValue(key), IngestSource.WATCHED_FOLDER)
                var committed = false
                try {
                    committed = app.automation.trySave(listOf(draft), folder)
                    if (committed) saved++
                } finally {
                    if (!committed) withContext(NonCancellable) {
                        // A cancelled save can have completed its Room transaction.
                        if (app.repository.getById(draft.id) == null) {
                            app.mediaStore.deleteFile(draft.mediaPath)
                            app.mediaStore.deleteFile(draft.thumbnailPath)
                        }
                    }
                }
                true
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                false
            }
            batch.record(key, success)
            store.edit {
                if (it[Options.folder] == folder) {
                    it[Options.seen] = batch.seen.toSet()
                    it[Options.retry] = batch.retry.toSet()
                }
            }
        }
        val skipped = pending.count { it in batch.seen } - saved
        report("Saved $saved · Skipped $skipped · ${files.size - batch.seen.size} left")
    }
}

class FolderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            (applicationContext as KeepByApp).container.automation.folders.scan()
            Result.success()
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Result.retry()
        }
    }
}
