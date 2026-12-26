package com.arsh.keepby.ui.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.data.repository.CaptureRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*

internal data class VaultUiState(
    val query: String = "",
    val category: CaptureCategory? = null,
    val records: List<CaptureSummary> = emptyList(),
    val now: Long = 0L,
    val loading: Boolean = true,
) {
    val items = records.filter { category == null || it.category == category }
    val counts = records.groupingBy { it.category }.eachCount()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class VaultViewModel(repository: CaptureRepository, clock: ClockProvider) : ViewModel() {
    private val query = MutableStateFlow("")
    private val category = MutableStateFlow<CaptureCategory?>(null)
    private val matches = query.flatMapLatest { text ->
        repository.search(text).map { list -> list.map { with(repository) { it.toSummary() } } }
    }
    val uiState = combine(query, category, matches) { text, filter, records ->
        VaultUiState(text, filter, records, clock.nowEpochMs(), false)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VaultUiState())

    fun search(text: String) { query.value = text }
    fun filter(value: CaptureCategory?) { category.value = value }
    fun reset() { search(""); filter(null) }
}
