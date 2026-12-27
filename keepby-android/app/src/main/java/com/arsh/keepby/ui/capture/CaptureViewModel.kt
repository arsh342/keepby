package com.arsh.keepby.ui.capture

import com.arsh.keepby.domain.automation.DuplicateIndex
import java.util.Locale
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.ads.AdController
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureDraft
import com.arsh.keepby.core.model.IngestSource
import com.arsh.keepby.domain.automation.readReceipt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException

internal data class CaptureReviewUiState(
    val options: Map<String, DeadlineOptions> = emptyMap(),
    val isProcessing: Boolean = false,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val statusMessage: String = "Reading receipt on device…",
    val drafts: List<CaptureDraft> = emptyList(),
    val batchOverflowPendingUris: List<Uri> = emptyList(),
    val pendingSource: IngestSource = IngestSource.PHOTO_PICKER,
    val errorMessage: String? = null,
    val automaticallySaved: Boolean = false,
    val savedSuccessfully: Boolean = false,
    val saving: Boolean = false,
    val duplicates: Map<String, String> = emptyMap(),
) {
    val canSave get() = drafts.isNotEmpty() && !saving && !isProcessing && drafts.all { draft ->
        !draft.parsed.category.customAlert ||
            (draft.parsed.expiryEpochMs != null && options[draft.id]?.valid(draft.parsed.category) == true)
    }
}

internal class CaptureViewModel(private val container: com.arsh.keepby.core.di.AppContainer) : ViewModel() {
    private val repository = container.repository
    private val mediaStore = container.mediaStore
    private val clock = container.clock
    private var duplicateIndex = DuplicateIndex(emptyList())
    private val _uiState = MutableStateFlow(CaptureReviewUiState())
    val uiState: StateFlow<CaptureReviewUiState> = _uiState.asStateFlow()

    internal fun ingestCameraPhoto(file: java.io.File) {
        ingestBatch(listOf(Uri.fromFile(file)), IngestSource.DOC_SCANNER)?.invokeOnCompletion { file.delete() }
    }

    fun ingestBatch(uris: List<Uri>, source: IngestSource, unlockedFullBatch: Boolean = false): kotlinx.coroutines.Job? {
        if (uris.isEmpty()) return null
        if (!unlockedFullBatch && uris.size > AdController.FREE_BATCH_LIMIT) {
            _uiState.update {
                it.copy(
                    batchOverflowPendingUris = uris,
                    pendingSource = source,
                )
            }
            return null
        }
        _uiState.update {
            it.copy(
                isProcessing = true,
                processedCount = 0,
                totalCount = uris.size,
                statusMessage = "Reading receipt on device…",
                errorMessage = null,
                batchOverflowPendingUris = emptyList(),
                savedSuccessfully = false,
            )
        }

        return viewModelScope.launch(Dispatchers.Default) {
            duplicateIndex = DuplicateIndex(repository.observeActiveVault().first())
            val newDrafts = mutableListOf<CaptureDraft>()
            var lastError: String? = null

            uris.forEachIndexed { index, uri ->
                _uiState.update { it.copy(processedCount = index) }
                try {
                    newDrafts += container.readReceipt(uri, source)
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    lastError = when (error) {
                        is com.arsh.keepby.data.files.ImportFailure -> error.reason
                        is SecurityException, is java.io.FileNotFoundException -> "Select the file again to grant access."
                        is java.io.IOException -> "Couldn’t copy the file. Check available storage and try again."
                        else -> "Couldn’t prepare the file for review. Try again."
                    }
                }
            }

            if (source == IngestSource.SHARE_SHEET && lastError == null && _uiState.value.drafts.isEmpty() &&
                container.automation.trySave(newDrafts)) {
                _uiState.value = CaptureReviewUiState(automaticallySaved = true)
                return@launch
            }
            duplicateIndex.compareFiles(_uiState.value.drafts + newDrafts)
            _uiState.update { state ->
                state.copy(
                    isProcessing = false,
                    processedCount = uris.size,
                    drafts = state.drafts + newDrafts,
                    duplicates = duplicateIndex.warnings(state.drafts + newDrafts),
                    options = state.options + newDrafts.filter { it.parsed.category.customAlert }
                        .associate { it.id to DeadlineOptions.forImport(it) },
                    errorMessage = lastError?.let { "${newDrafts.size} of ${uris.size} imported. $it" },
                )
            }
        }
    }

    fun consumeAutomaticSave() = _uiState.update { it.copy(automaticallySaved = false) }

    fun processOnlyFirstFive() {
        val pending = _uiState.value.batchOverflowPendingUris.take(AdController.FREE_BATCH_LIMIT)
        val source = _uiState.value.pendingSource
        ingestBatch(pending, source, unlockedFullBatch = true)
    }

    fun unlockAndProcessFullBatch() {
        val pending = _uiState.value.batchOverflowPendingUris
        val source = _uiState.value.pendingSource
        ingestBatch(pending, source, unlockedFullBatch = true)
    }

    fun dismissBatchOverflow() {
        _uiState.update { it.copy(batchOverflowPendingUris = emptyList()) }
    }

    fun updateOptions(id: String, options: DeadlineOptions) {
        _uiState.update { it.copy(options = it.options + (id to options)) }
    }

    fun updateDraft(draftId: String, transform: (CaptureDraft) -> CaptureDraft) {
        _uiState.update { state ->
            var options = state.options
            val drafts = state.drafts.map { draft ->
                if (draft.id != draftId) return@map draft
                val edited = transform(draft)
                if (edited.parsed.category == draft.parsed.category) {
                    edited.copy(manualDeadline = draft.manualDeadline ||
                        edited.parsed.expiryEpochMs != draft.parsed.expiryEpochMs)
                } else {
                    val picked = if (draft.manualDeadline) draft.parsed.eventStartEpochMs ?: draft.parsed.expiryEpochMs else null
                    val changed = edited.copy(parsed = edited.parsed.copy(deadlineHint = null, verifiedDeadline = false))
                        .withCategoryDates(picked)
                    options = if (changed.parsed.category.customAlert) {
                        options + (draft.id to DeadlineOptions.forImport(changed))
                    } else options - draft.id
                    changed
                }
            }
            val changedIds = drafts.zip(state.drafts).any { (a, b) ->
                a.parsed.orderId != b.parsed.orderId || a.parsed.vendor != b.parsed.vendor
            }
            state.copy(drafts = drafts, options = options,
                duplicates = if (changedIds) duplicateIndex.warnings(drafts) else state.duplicates)
        }
    }

    private fun CaptureDraft.withCategoryDates(picked: Long?): CaptureDraft {
        val zone = java.time.ZoneId.systemDefault()
        fun day(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val origin = day(parsed.purchaseEpochMs ?: clock.nowEpochMs())
        val date = picked?.let { day(it) } ?: when (parsed.category) {
            CaptureCategory.WARRANTY -> origin.plusMonths(warrantyMonths.toLong())
            CaptureCategory.RETURN_REFUND -> origin.plusDays(returnDays.toLong())
            CaptureCategory.EVENT_TICKET -> origin
            CaptureCategory.TEMP_CODE -> origin.plusDays(7)
            else -> com.arsh.keepby.domain.parser.DeadlineSignals.deadline(
                ocrText, parsed.category, com.arsh.keepby.domain.parser.DateExtractor(), Locale.getDefault(),
            )
        }
        val dates = date?.let { com.arsh.keepby.domain.reminder.DeadlinePolicy.importDates(it, parsed.category, zone) }
        return copy(parsed = parsed.copy(expiryEpochMs = dates?.expiry, eventStartEpochMs = dates?.eventStart))
    }

    fun discardDraft(draftId: String) {
        if (_uiState.value.saving || _uiState.value.isProcessing) return
        val removed = _uiState.value.drafts.firstOrNull { it.id == draftId }
        _uiState.update { state ->
            val remaining = state.drafts.filterNot { it.id == draftId }
            state.copy(drafts = remaining, options = state.options - draftId, duplicates = duplicateIndex.warnings(remaining))
        }
        if (removed != null) {
            viewModelScope.launch {
                mediaStore.deleteFile(removed.mediaPath)
                mediaStore.deleteFile(removed.thumbnailPath)
            }
        }
    }

    fun saveAll(onDone: () -> Unit) {
        val state = _uiState.value
        if (!state.canSave) return
        val currentDrafts = state.drafts.map { draft ->
            state.options[draft.id]?.let { draft.applyOptions(it) } ?: draft
        }
        _uiState.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                repository.saveDrafts(currentDrafts)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(saving = false, errorMessage = "Couldn’t save. Please try again.") }
                return@launch
            }
            duplicateIndex = DuplicateIndex(emptyList())
            _uiState.update { CaptureReviewUiState(savedSuccessfully = true) }
            onDone()
        }
    }

    fun clearAllDrafts(onDone: () -> Unit) {
        duplicateIndex = DuplicateIndex(emptyList())
        val toDelete = _uiState.value.drafts
        _uiState.update { CaptureReviewUiState() }
        viewModelScope.launch {
            toDelete.forEach { d ->
                mediaStore.deleteFile(d.mediaPath)
                mediaStore.deleteFile(d.thumbnailPath)
            }
            onDone()
        }
    }
}
