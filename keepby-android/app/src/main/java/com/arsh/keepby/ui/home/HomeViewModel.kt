package com.arsh.keepby.ui.home

import com.arsh.keepby.domain.reminder.agendaFor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.data.repository.CaptureRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

internal class HomeViewModel(repository: CaptureRepository, clock: ClockProvider, onAdvanced: () -> Unit) : ViewModel() {
    private val minutes = flow {
        var lastDate: LocalDate? = null
        while (true) {
            val now = clock.nowEpochMs()
            val date = clock.today()
            if (date != lastDate && repository.advanceRepeats(now)) onAdvanced()
            lastDate = date
            emit(now)
            delay(60_000L - now % 60_000L)
        }
    }
    val agenda = combine(repository.observeActiveSummaries(), minutes) { records, now ->
        agendaFor(records, now)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
}
