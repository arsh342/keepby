package com.arsh.keepby.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.keepByDataStore: DataStore<Preferences> by preferencesDataStore(name = "keepby_prefs")

data class UserSettingsSnapshot(
    val appLockEnabled: Boolean = false,
    val themeMode: String = "system", // "system" | "light" | "dark"
    val defaultReturnDays: Int = 14,
    val defaultWarrantyMonths: Int = 12,
    val weeklyDay: Int = 0,
    val lastWeekly: String? = null,
    val warrantyLead: Int = 14,
    val snoozeHours: Int = 1,
    val digestEnabled: Boolean = true,
    val digestHour: Int = 20,
    val digestMinute: Int = 0,
    val onboardingCompleted: Boolean = false,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastTriageDate: String? = null,
    val lastDigestDateKey: String? = null,
    val batchUnlockRemaining: Int = 0,
    val rulesEtag: String? = null,
)

/**
 * Preferences DataStore 1.3.0 backing settings, streaks, and ad cooldown caps.
 * Verify libdatastore_shared_counter.so 16 KB alignment in APK Analyzer before Feb 1, 2027.
 */
class UserPrefsStore internal constructor(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.keepByDataStore)

    object Keys {
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_RETURN_DAYS = intPreferencesKey("default_return_days")
        val DEFAULT_WARRANTY_MONTHS = intPreferencesKey("default_warranty_months")
        val WEEKLY_DAY = intPreferencesKey("weekly_day")
        val LAST_WEEKLY = stringPreferencesKey("last_weekly")
        val WARRANTY_LEAD = intPreferencesKey("warranty_lead")
        val SNOOZE_HOURS = intPreferencesKey("snooze_hours")
        val DIGEST_HOUR = intPreferencesKey("digest_hour")
        val DIGEST_MINUTE = intPreferencesKey("digest_minute")
        val DIGEST_ENABLED = booleanPreferencesKey("digest_enabled")
        val REMINDER_OFFERED = booleanPreferencesKey("reminder_offered")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val CURRENT_STREAK = intPreferencesKey("current_streak")
        val BEST_STREAK = intPreferencesKey("best_streak")
        val LAST_TRIAGE_DATE = stringPreferencesKey("last_triage_date")
        val LAST_DIGEST_DATE = stringPreferencesKey("last_digest_date")
        val LAST_INTERSTITIAL_MS = longPreferencesKey("last_interstitial_ms")
        val APP_OPEN_COUNT_TODAY = intPreferencesKey("app_open_count_today")
        val APP_OPEN_DATE = stringPreferencesKey("app_open_date")
        val RULES_ETAG = stringPreferencesKey("retailer_rules_etag")
        val BATCH_UNLOCK_REMAINING = intPreferencesKey("batch_unlock_remaining")
        val CUSTOM_RULES_UNLOCKED = intPreferencesKey("custom_rules_unlocked")
    }

    val settingsFlow: Flow<UserSettingsSnapshot> = store.data.map { p ->
        UserSettingsSnapshot(
            appLockEnabled = p[Keys.APP_LOCK] ?: false,
            themeMode = p[Keys.THEME_MODE] ?: "system",
            defaultReturnDays = p[Keys.DEFAULT_RETURN_DAYS] ?: 14,
            defaultWarrantyMonths = p[Keys.DEFAULT_WARRANTY_MONTHS] ?: 12,
            weeklyDay = p[Keys.WEEKLY_DAY] ?: 0,
            lastWeekly = p[Keys.LAST_WEEKLY],
            warrantyLead = p[Keys.WARRANTY_LEAD] ?: 14,
            snoozeHours = p[Keys.SNOOZE_HOURS] ?: 1,
            digestEnabled = p[Keys.DIGEST_ENABLED] ?: true,
            digestHour = p[Keys.DIGEST_HOUR] ?: 20,
            digestMinute = p[Keys.DIGEST_MINUTE] ?: 0,
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            currentStreak = p[Keys.CURRENT_STREAK] ?: 0,
            bestStreak = p[Keys.BEST_STREAK] ?: 0,
            lastTriageDate = p[Keys.LAST_TRIAGE_DATE],
            lastDigestDateKey = p[Keys.LAST_DIGEST_DATE],
            batchUnlockRemaining = p[Keys.BATCH_UNLOCK_REMAINING] ?: 0,
            rulesEtag = p[Keys.RULES_ETAG],
        )
    }

    val defaultReturnDays: Flow<Int> = settingsFlow.map { it.defaultReturnDays }
    val currentStreak: Flow<Int> = settingsFlow.map { it.currentStreak }
    val onboardingCompleted: Flow<Boolean> = settingsFlow.map { it.onboardingCompleted }

    suspend fun snapshot(): UserSettingsSnapshot = settingsFlow.first()

    suspend fun getLastInterstitialMs(): Long =
        store.data.first()[Keys.LAST_INTERSTITIAL_MS] ?: 0L

    suspend fun setLastInterstitialMs(epochMs: Long) {
        store.edit { it[Keys.LAST_INTERSTITIAL_MS] = epochMs }
    }

    suspend fun getAppOpenState(): Pair<String?, Int> {
        val p = store.data.first()
        return p[Keys.APP_OPEN_DATE] to (p[Keys.APP_OPEN_COUNT_TODAY] ?: 0)
    }

    suspend fun recordAppOpen(dateKey: String, count: Int) {
        store.edit {
            it[Keys.APP_OPEN_DATE] = dateKey
            it[Keys.APP_OPEN_COUNT_TODAY] = count
        }
    }

    // Serialize privacy-sensitive output with changes to the lock setting.
    private val privacyMutex = Mutex()

    suspend fun <T> withLockSetting(publish: (Boolean) -> T): T = privacyMutex.withLock {
        publish(snapshot().appLockEnabled)
    }

    suspend fun setAppLock(enabled: Boolean) = privacyMutex.withLock {
        store.edit { it[Keys.APP_LOCK] = enabled }
    }

    suspend fun setThemeMode(mode: String) {
        val normalized = when (mode.lowercase()) {
            "light", "dark", "system" -> mode.lowercase()
            else -> "system"
        }
        store.edit { it[Keys.THEME_MODE] = normalized }
    }

    suspend fun setDefaultReturnDays(days: Int) {
        store.edit { it[Keys.DEFAULT_RETURN_DAYS] = days }
    }

    suspend fun setDefaultWarrantyMonths(months: Int) {
        store.edit { it[Keys.DEFAULT_WARRANTY_MONTHS] = months }
    }

    suspend fun setReminderOptions(day: Int, lead: Int, snooze: Int) {
        store.edit {
            it[Keys.WEEKLY_DAY] = day
            it[Keys.WARRANTY_LEAD] = lead
            it[Keys.SNOOZE_HOURS] = snooze
        }
    }

    suspend fun markWeekly(date: String) {
        store.edit { it[Keys.LAST_WEEKLY] = date }
    }

    suspend fun setDigestEnabled(enabled: Boolean) {
        store.edit { it[Keys.DIGEST_ENABLED] = enabled }
    }

    suspend fun setDigestTime(hour: Int, minute: Int) {
        store.edit {
            it[Keys.DIGEST_HOUR] = hour.coerceIn(0, 23)
            it[Keys.DIGEST_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setLastDigestDateKey(dateKey: String) {
        store.edit { it[Keys.LAST_DIGEST_DATE] = dateKey }
    }

    suspend fun claimReminderOffer(): Boolean {
        var first = false
        store.edit { prefs ->
            first = prefs[Keys.REMINDER_OFFERED] != true
            if (first) prefs[Keys.REMINDER_OFFERED] = true
        }
        return first
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        store.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateStreak(streak: Int, dateKey: String) {
        store.edit {
            it[Keys.CURRENT_STREAK] = streak
            val prevBest = it[Keys.BEST_STREAK] ?: 0
            if (streak > prevBest) it[Keys.BEST_STREAK] = streak
            it[Keys.LAST_TRIAGE_DATE] = dateKey
        }
    }

    suspend fun setRulesEtag(etag: String?) {
        store.edit {
            if (etag.isNullOrBlank()) it.remove(Keys.RULES_ETAG) else it[Keys.RULES_ETAG] = etag
        }
    }

    suspend fun getExtraCustomRulesUnlocked(): Int =
        store.data.first()[Keys.CUSTOM_RULES_UNLOCKED] ?: 0

    suspend fun grantExtraCustomRuleSlot() {
        store.edit {
            it[Keys.CUSTOM_RULES_UNLOCKED] = (it[Keys.CUSTOM_RULES_UNLOCKED] ?: 0) + 1
        }
    }

    suspend fun setBatchUnlockRemaining(remaining: Int) {
        store.edit { it[Keys.BATCH_UNLOCK_REMAINING] = remaining.coerceAtLeast(0) }
    }
}
