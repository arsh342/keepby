package com.arsh.keepby.domain.automation

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.arsh.keepby.core.di.AppContainer
import com.arsh.keepby.core.model.*
import com.arsh.keepby.data.db.CaptureEntity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.automationPrefs by preferencesDataStore("automation")

internal object Options {
    val shared = booleanPreferencesKey("shared")
    val reminders = booleanPreferencesKey("reminders")
    val calendar = stringPreferencesKey("calendar")
    val calendarError = booleanPreferencesKey("calendar_error")
    val folder = stringPreferencesKey("folder")
    val retry = stringSetPreferencesKey("retry")
    val seen = stringSetPreferencesKey("seen")
    val status = stringPreferencesKey("status")
}

internal fun ParsedCaptureResult.canAutomate(now: Long): Boolean {
    if (warnings.isNotEmpty() || (eventStartEpochMs ?: expiryEpochMs ?: return false) <= now ||
        confidence < 0.72f || category == CaptureCategory.TEMP_CODE) return false
    return verifiedDeadline
}

internal class Automation(private val app: AppContainer) {
    val store = app.appContext.automationPrefs
    val calendars = CalendarExport(app.appContext)
    val folders = FolderChecks(app, store)
    private val mutex = Mutex()

    private val sensitive = Regex("""(?i)\b(?:otp|one[- ]time (?:passcode|password|code)|verification code|password)\b""")

    suspend fun trySave(drafts: List<CaptureDraft>, folder: String? = null): Boolean = try {
        mutex.withLock {
            val prefs = store.data.first()
            if (drafts.isEmpty() || drafts.any {
                sensitive.containsMatchIn(it.ocrText) || !it.parsed.canAutomate(app.clock.nowEpochMs()) ||
                    when (it.ingestSource) {
                        IngestSource.SHARE_SHEET -> prefs[Options.shared] != true
                        IngestSource.WATCHED_FOLDER -> folder == null || folder != prefs[Options.folder]
                        else -> true
                    }
            }) return false
            val index = DuplicateIndex(app.repository.observeActiveVault().first())
            index.compareFiles(drafts)
            if (index.warnings(drafts).isNotEmpty()) return false
            val current = store.data.first()
            if (folder != current[Options.folder] && folder != null) return false
            if (folder == null && current[Options.shared] != true) return false
            withContext(NonCancellable) {
                app.repository.saveDrafts(drafts.map {
                    it.copy(leadDays = if (current[Options.reminders] == true) null else -1)
                })
            }
            true
        }
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        // A failure after the Room commit must not delete an attached original.
        if (drafts.isNotEmpty() && drafts.all { app.repository.getById(it.id) != null }) true
        else if (folder != null) throw error else false
    }

    // Calendar failure must never undo a successful Room save or remove its media.
    suspend fun export(rows: List<CaptureEntity>) = withContext(NonCancellable + Dispatchers.IO) {
        try {
            val key = store.data.first()[Options.calendar] ?: return@withContext
            val target = calendars.targets().first { it.key == key }
            var failed = false
            for (row in rows) {
                if (store.data.first()[Options.calendar] != key) break
                try {
                    if (calendars.insert(target, row, app.clock.nowEpochMs())) app.repository.markCalendarExported(row.id)
                } catch (error: Exception) {
                    failed = true
                    if (error is SecurityException) break
                }
            }
            if (failed) store.edit { if (it[Options.calendar] == key) it[Options.calendarError] = true }
        } catch (_: Exception) {
            try { store.edit { it[Options.calendarError] = true } } catch (_: java.io.IOException) { /* Storage unavailable. */ }
        }
        Unit
    }
}
