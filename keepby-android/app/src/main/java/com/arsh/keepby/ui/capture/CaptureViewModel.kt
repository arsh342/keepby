package com.arsh.keepby.ui.capture

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.ads.AdController
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureDraft
import com.arsh.keepby.core.model.IngestSource
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.data.files.PrivateMediaStore
import com.arsh.keepby.data.prefs.UserPrefsStore
import com.arsh.keepby.data.repository.CaptureRepository
import com.arsh.keepby.domain.ocr.MlKitOcrEngine
import com.arsh.keepby.domain.ocr.PdfRasterizer
import com.arsh.keepby.domain.parser.CaptureParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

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
    val savedSuccessfully: Boolean = false,
    val saving: Boolean = false,
    val duplicates: Map<String, String> = emptyMap(),
) {
    val canSave get() = drafts.isNotEmpty() && !saving && !isProcessing && drafts.all { draft ->
        !draft.parsed.category.customAlert ||
            (draft.parsed.expiryEpochMs != null && options[draft.id]?.valid(draft.parsed.category) == true)
    }
}

internal class CaptureViewModel(
    private val repository: CaptureRepository,
    private val mediaStore: PrivateMediaStore,
    private val ocrEngine: MlKitOcrEngine,
    private val pdfRasterizer: PdfRasterizer,
    private val parser: CaptureParser,
    private val prefsStore: UserPrefsStore,
    private val clock: ClockProvider,
) : ViewModel() {
    private var duplicateIndex = DuplicateIndex(emptyList())
    private val _uiState = MutableStateFlow(CaptureReviewUiState())
    val uiState: StateFlow<CaptureReviewUiState> = _uiState.asStateFlow()

    fun ingestBatch(uris: List<Uri>, source: IngestSource, unlockedFullBatch: Boolean = false) {
        if (uris.isEmpty()) return
        if (!unlockedFullBatch && uris.size > AdController.FREE_BATCH_LIMIT) {
            _uiState.update {
                it.copy(
                    batchOverflowPendingUris = uris,
                    pendingSource = source,
                )
            }
            return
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

        viewModelScope.launch(Dispatchers.Default) {
            val prefs = prefsStore.snapshot()
            val rules = repository.retailerRuleHints()
            duplicateIndex = DuplicateIndex(repository.observeActiveVault().first())
            val nowMs = clock.nowEpochMs()
            val locale = Locale.getDefault()
            val newDrafts = mutableListOf<CaptureDraft>()
            var lastError: String? = null

            uris.forEachIndexed { index, uri ->
                _uiState.update { it.copy(processedCount = index) }
                var path: String? = null
                var thumbPath: String? = null
                try {
                    val imported = mediaStore.importUri(uri)
                    path = imported.path
                    thumbPath = imported.thumbnailPath
                    val ocrText = if (imported.mimeType.contains("pdf", ignoreCase = true)) {
                        val bitmaps = pdfRasterizer.renderPages(File(imported.path), maxPages = 2)
                        try {
                            bitmaps.firstOrNull()?.let { firstPage ->
                                thumbPath = mediaStore.saveBitmapThumbnail(firstPage, imported.id)
                            }
                            buildString {
                                bitmaps.forEachIndexed { pageIndex, bmp ->
                                    if (pageIndex > 0) append('\n')
                                    append(ocrEngine.recognize(bmp))
                                }
                            }
                        } finally {
                            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
                        }
                    } else {
                        val bmp = withContext(Dispatchers.IO) {
                            mediaStore.decodeBoundedBitmap(imported.path, maxSidePx = 1600)
                        }
                        if (bmp != null) {
                            try {
                                ocrEngine.recognize(bmp)
                            } finally {
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        } else {
                            ocrEngine.recognize(Uri.fromFile(File(imported.path)))
                        }
                    }

                    val parsed = parser.parse(
                        rawText = ocrText,
                        locale = locale,
                        capturedEpochMs = nowMs,
                        defaultReturnDays = prefs.defaultReturnDays,
                        defaultWarrantyMonths = prefs.defaultWarrantyMonths,
                        retailerRules = rules,
                    )
                    val rule = rules.firstOrNull { it.merchantKey == parsed.matchedRetailerKey }
                    newDrafts += CaptureDraft(
                        warrantyMonths = rule?.warrantyMonths?.takeIf { it > 0 } ?: prefs.defaultWarrantyMonths,
                        returnDays = rule?.returnDays ?: prefs.defaultReturnDays,
                        id = imported.id,
                        mediaPath = imported.path,
                        thumbnailPath = thumbPath,
                        mimeType = imported.mimeType,
                        fileSizeBytes = imported.sizeBytes,
                        ingestSource = source,
                        ocrText = ocrText,
                        parsed = parsed,
                    )
                } catch (error: Exception) {
                    withContext(NonCancellable) {
                        mediaStore.deleteFile(path)
                        mediaStore.deleteFile(thumbPath)
                    }
                    if (error is CancellationException) throw error
                    lastError = "Choose an unlocked PDF or readable image up to 64 MB."
                }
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
                    val changed = edited.copy(parsed = edited.parsed.copy(deadlineHint = null)).withCategoryDates()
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

    private fun CaptureDraft.withCategoryDates(): CaptureDraft {
        val origin = parsed.purchaseEpochMs ?: clock.nowEpochMs()
        val start = java.time.Instant.ofEpochMilli(origin).atZone(java.time.ZoneId.systemDefault())
        val end = when (parsed.category) {
            CaptureCategory.WARRANTY -> start.plusMonths(warrantyMonths.toLong())
            CaptureCategory.RETURN_REFUND -> start.plusDays(returnDays.toLong())
            CaptureCategory.EVENT_TICKET -> start.plusDays(1)
            CaptureCategory.BILL, CaptureCategory.SUBSCRIPTION, CaptureCategory.COUPON, CaptureCategory.REMINDER -> {
                val date = if (manualDeadline) parsed.expiryEpochMs?.let {
                    java.time.Instant.ofEpochMilli(it).atZone(start.zone).toLocalDate()
                } else com.arsh.keepby.domain.parser.DeadlineSignals.deadline(
                    ocrText, parsed.category, com.arsh.keepby.domain.parser.DateExtractor(), Locale.getDefault(),
                )
                return copy(parsed = parsed.copy(
                    expiryEpochMs = date?.let { com.arsh.keepby.domain.reminder.DeadlinePolicy.manualDeadline(it, null, start.zone) },
                    eventStartEpochMs = null,
                ))
            }
            CaptureCategory.TEMP_CODE -> start.plusDays(7)
        }
        return copy(parsed = parsed.copy(
            expiryEpochMs = if (manualDeadline) parsed.expiryEpochMs else end.toInstant().toEpochMilli(),
            eventStartEpochMs = origin.takeIf { parsed.category == CaptureCategory.EVENT_TICKET },
        ))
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
