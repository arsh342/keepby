package com.arsh.keepby.ui.triage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.data.prefs.UserPrefsStore
import com.arsh.keepby.data.repository.CaptureRepository
import com.arsh.keepby.ui.components.TriageSwipeDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private data class TriageSessionCounters(
    val reviewed: Int,
    val deleted: Int,
    val bytesReclaimed: Long,
    val completed: Boolean,
    val message: String?,
)

data class TriageUiState(
    val queue: List<CaptureEntity> = emptyList(),
    val reviewedCount: Int = 0,
    val deletedCount: Int = 0,
    val sessionBytesReclaimed: Long = 0L,
    val totalReclaimedBytes: Long = 0L,
    val currentStreak: Int = 0,
    val streakLapsed: Boolean = false,
    val completedSession: Boolean = false,
    val lastCompletedMessage: String? = null,
    val nowEpochMs: Long = 0L,
)

class TriageViewModel(
    private val repository: CaptureRepository,
    private val prefsStore: UserPrefsStore,
    private val clock: ClockProvider,
) : ViewModel() {
    private val reviewedCount = MutableStateFlow(0)
    private val deletedCount = MutableStateFlow(0)
    private val sessionBytes = MutableStateFlow(0L)
    private val completedSession = MutableStateFlow(false)
    private val lastMessage = MutableStateFlow<String?>(null)
    private var pendingInterstitial = false

    val uiState: StateFlow<TriageUiState> = combine(
        repository.observeTriageQueue(),
        repository.observeTotalBytesReclaimed(),
        prefsStore.settingsFlow,
        combine(reviewedCount, deletedCount, sessionBytes, completedSession, lastMessage) { r, d, b, c, m ->
            TriageSessionCounters(r, d, b, c, m)
        },
    ) { queue, totalReclaimed, prefs, local ->
        val today = Formatters.formatIsoDateKey(clock.nowEpochMs())
        val lapsed = prefs.bestStreak > 0 &&
            prefs.lastTriageDate != null &&
            prefs.lastTriageDate != today &&
            !Formatters.isYesterday(prefs.lastTriageDate, today)
        TriageUiState(
            queue = queue,
            reviewedCount = local.reviewed,
            deletedCount = local.deleted,
            sessionBytesReclaimed = local.bytesReclaimed,
            totalReclaimedBytes = totalReclaimed,
            currentStreak = prefs.currentStreak,
            streakLapsed = lapsed,
            completedSession = local.completed,
            lastCompletedMessage = local.message,
            nowEpochMs = clock.nowEpochMs(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TriageUiState(nowEpochMs = clock.nowEpochMs()),
    )

    private var activeAction: kotlinx.coroutines.Job? = null

    fun act(entity: CaptureEntity, direction: TriageSwipeDirection, onQueueCompleted: () -> Unit) {
        if (activeAction?.isActive == true || uiState.value.queue.firstOrNull()?.id != entity.id) return
        activeAction = viewModelScope.launch {
            val remainingBefore = uiState.value.queue.size
            when (direction) {
                TriageSwipeDirection.LEFT_DELETE -> {
                    val freed = repository.deleteAndReclaim(entity)
                    deletedCount.value += 1
                    sessionBytes.value += freed
                    lastMessage.value = if (freed == 0L) "Deleted ${entity.title}" else "Deleted ${entity.title} (${Formatters.formatBytes(freed)} freed)"
                }
                TriageSwipeDirection.RIGHT_SNOOZE -> {
                    repository.snoozeByDays(entity, days = 7)
                    lastMessage.value = "Snoozed ${entity.title} (+7 days)"
                }
                TriageSwipeDirection.UP_WARRANTY -> {
                    repository.promoteToWarranty(entity.id)
                    lastMessage.value = if (entity.category == "WARRANTY") {
                        "Kept warranty and snoozed review for 7 days"
                    } else "Moved ${entity.title} to Warranty Vault"
                }
            }
            reviewedCount.value += 1
            if (remainingBefore <= 1) {
                repository.recordTriageSession(reviewedCount.value - deletedCount.value)
                completedSession.value = true
                if (!pendingInterstitial) {
                    pendingInterstitial = true
                    onQueueCompleted()
                }
            }
        }
    }

    fun restoreStreak() {
        viewModelScope.launch {
            val prefs = prefsStore.snapshot()
            val today = Formatters.formatIsoDateKey(clock.nowEpochMs())
            val restored = maxOf(prefs.bestStreak, prefs.currentStreak + 1)
            prefsStore.updateStreak(restored, today)
        }
    }

    fun resetSessionCounters() {
        reviewedCount.value = 0
        deletedCount.value = 0
        sessionBytes.value = 0L
        completedSession.value = false
        lastMessage.value = null
        pendingInterstitial = false
    }
}
