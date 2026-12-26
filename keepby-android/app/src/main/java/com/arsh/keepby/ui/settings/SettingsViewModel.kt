package com.arsh.keepby.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.ads.AdController
import com.arsh.keepby.data.db.RetailerRuleEntity
import com.arsh.keepby.data.prefs.UserPrefsStore
import com.arsh.keepby.data.prefs.UserSettingsSnapshot
import com.arsh.keepby.data.remote.RulesSyncResult
import com.arsh.keepby.data.repository.CaptureRepository
import com.arsh.keepby.domain.reminder.AlertScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val prefs: UserSettingsSnapshot = UserSettingsSnapshot(),
    val retailerRules: List<RetailerRuleEntity> = emptyList(),
    val syncStatus: String? = null,
    val isSyncing: Boolean = false,
)

class SettingsViewModel(
    private val repository: CaptureRepository,
    private val prefsStore: UserPrefsStore,
    private val alertScheduler: AlertScheduler,
) : ViewModel() {
    private val syncStatus = MutableStateFlow<String?>(null)
    private val isSyncing = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        prefsStore.settingsFlow,
        repository.observeRetailerRules(),
        syncStatus,
        isSyncing,
    ) { prefs, rules, status, syncing ->
        SettingsUiState(
            prefs = prefs,
            retailerRules = rules,
            syncStatus = status,
            isSyncing = syncing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefsStore.setThemeMode(mode) }
    }

    fun setDefaultReturnDays(days: Int) {
        viewModelScope.launch { prefsStore.setDefaultReturnDays(days) }
    }

    fun setDefaultWarrantyMonths(months: Int) {
        viewModelScope.launch { prefsStore.setDefaultWarrantyMonths(months) }
    }

    fun setReminderOptions(day: Int, lead: Int, snooze: Int) {
        viewModelScope.launch {
            prefsStore.setReminderOptions(day, lead, snooze)
            alertScheduler.triggerImmediateSweep()
        }
    }

    fun setDigestEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setDigestEnabled(enabled) }
    }

    fun setDigestTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            prefsStore.setDigestTime(hour, minute)
            // Re-align the periodic sweep so a run lands on the new digest time.
            alertScheduler.rescheduleDailyDigest(hour, minute)
        }
    }

    suspend fun needsRewardForNewCustomRule(): Boolean {
        val used = repository.countUserCustomRules()
        val extraUnlocked = prefsStore.getExtraCustomRulesUnlocked()
        return used >= AdController.FREE_CUSTOM_RULES_LIMIT + extraUnlocked
    }

    fun grantExtraCustomRuleSlot() {
        viewModelScope.launch { prefsStore.grantExtraCustomRuleSlot() }
    }

    fun addCustomRule(name: String, returnDays: Int, warrantyMonths: Int) {
        viewModelScope.launch {
            repository.saveCustomRetailerRule(name, returnDays, warrantyMonths)
        }
    }

    fun deleteRule(merchantKey: String) {
        viewModelScope.launch { repository.deleteRetailerRule(merchantKey) }
    }

    fun syncRetailerRules() {
        viewModelScope.launch {
            isSyncing.value = true
            syncStatus.value = "Checking retailer defaults…"
            val result = repository.syncRetailerRules()
            syncStatus.value = when (result) {
                is RulesSyncResult.Updated -> "Updated ${result.payload.retailers.size} retailer rules."
                RulesSyncResult.NotModified -> "Retailer rules already up to date."
                is RulesSyncResult.Failed -> "Offline or unavailable (${result.reason}). Using bundled rules."
            }
            isSyncing.value = false
        }
    }
}
