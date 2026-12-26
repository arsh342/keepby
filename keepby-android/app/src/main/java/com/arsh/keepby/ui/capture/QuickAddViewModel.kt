package com.arsh.keepby.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureDraft
import com.arsh.keepby.core.model.IngestSource
import com.arsh.keepby.core.model.ParsedCaptureResult
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.data.repository.CaptureRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

internal data class ManualEntry(
    val title: String,
    val category: CaptureCategory,
    val date: LocalDate,
    val time: LocalTime,
    val code: String,
    val options: DeadlineOptions = DeadlineOptions.defaults(category),
) {
    fun draft(id: String, zone: ZoneId = ZoneId.systemDefault()): CaptureDraft {
        require(title.isNotBlank() && options.valid(category))
        val event = category == CaptureCategory.EVENT_TICKET
        val deadline = com.arsh.keepby.domain.reminder.DeadlinePolicy.manualDeadline(date, time.takeIf { event }, zone)
        return CaptureDraft(
            id = id, ingestSource = IngestSource.MANUAL, mediaPath = "", thumbnailPath = null,
            mimeType = "text/plain", fileSizeBytes = 0, ocrText = "", manualDeadline = true,
            schedule = if (category.canRepeat) options.schedule(date) else null,
            leadDays = options.lead.takeIf { category.customAlert },
            parsed = ParsedCaptureResult(
                category = category, confidence = 1f, title = title.trim(), vendor = null,
                orderId = null, serialOrImei = null, detectedUrl = null, purchaseEpochMs = null,
                amountMinor = options.minor.takeIf { category.tracksCost },
                currencyCode = options.currency.takeIf { category.tracksCost && options.minor != null },
                expiryEpochMs = deadline,
                eventStartEpochMs = deadline.takeIf { event },
                codeValue = code.trim().takeIf { category.acceptsCode && it.isNotEmpty() },
            ),
        )
    }
}

internal enum class SaveState { Ready, Saving, Past, Failed, Saved }

internal class QuickAddViewModel(
    private val repository: CaptureRepository,
    private val clock: ClockProvider,
) : ViewModel() {
    private val id = UUID.randomUUID().toString()
    private val state = MutableStateFlow(SaveState.Ready)
    val result = state.asStateFlow()

    fun save(entry: ManualEntry) {
        if (state.value == SaveState.Saving || state.value == SaveState.Saved || entry.title.isBlank() || !entry.options.valid(entry.category)) return
        val draft = entry.draft(id)
        if (requireNotNull(draft.parsed.expiryEpochMs) <= clock.nowEpochMs()) {
            state.value = SaveState.Past
            return
        }
        state.value = SaveState.Saving
        viewModelScope.launch {
            try {
                repository.saveDrafts(listOf(draft))
                state.value = SaveState.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = SaveState.Failed
            }
        }
    }
}
