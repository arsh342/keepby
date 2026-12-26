package com.arsh.keepby.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.data.files.PrivateMediaStore
import com.arsh.keepby.data.repository.CaptureRepository
import com.arsh.keepby.domain.export.PdfClaimGenerator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class DetailUiState(
    val entity: CaptureEntity? = null,
    val nowEpochMs: Long = 0L,
    val isLoaded: Boolean = false,
)

class DetailViewModel(
    private val captureId: String,
    private val repository: CaptureRepository,
    private val pdfClaimGenerator: PdfClaimGenerator,
    private val mediaStore: PrivateMediaStore,
    private val clock: ClockProvider,
) : ViewModel() {
    val uiState: StateFlow<DetailUiState> = repository.observeById(captureId)
        .map { entity -> DetailUiState(entity = entity, nowEpochMs = clock.nowEpochMs(), isLoaded = true) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DetailUiState(nowEpochMs = clock.nowEpochMs()),
        )

    fun saveChanges(updated: CaptureEntity, onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.save(updated.copy(updatedAtEpochMs = clock.nowEpochMs()))
            onSaved()
        }
    }

    fun promoteToWarranty() {
        viewModelScope.launch {
            repository.promoteToWarranty(captureId)
        }
    }

    fun markCalendarExported() {
        viewModelScope.launch {
            repository.markCalendarExported(captureId)
        }
    }

    fun deleteCapture(onDeleted: (Long) -> Unit) {
        val entity = uiState.value.entity ?: return
        viewModelScope.launch {
            val freed = repository.deleteAndReclaim(entity)
            onDeleted(freed)
        }
    }

    fun exportClaimPdf(onReady: (File) -> Unit, onError: (String) -> Unit) {
        val entity = uiState.value.entity ?: return onError("Record missing.")
        viewModelScope.launch {
            runCatching {
                val out = mediaStore.exportFile("keepby_claim_${entity.id.take(8)}.pdf")
                pdfClaimGenerator.generate(entity, out)
            }.onSuccess(onReady)
                .onFailure { onError(it.message ?: "PDF generation failed.") }
        }
    }

    fun categoryOf(entity: CaptureEntity): CaptureCategory =
        runCatching { CaptureCategory.valueOf(entity.category) }.getOrDefault(CaptureCategory.RETURN_REFUND)
}
