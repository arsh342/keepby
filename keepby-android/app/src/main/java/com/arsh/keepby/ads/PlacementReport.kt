package com.arsh.keepby.ads

import android.content.Context
import androidx.core.content.edit
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import java.math.BigDecimal
import java.time.LocalDate

/** Opt-in, per-install diagnostics. Keys contain a day, a fixed placement name and a counter only. */
internal object PlacementReport {
    private const val ENABLED = "enabled"
    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences("placement_report", Context.MODE_PRIVATE)

    fun enabled(context: Context) = prefs(context).getBoolean(ENABLED, false)

    @Synchronized fun enable(context: Context, enabled: Boolean) {
        prefs(context).edit { clear(); putBoolean(ENABLED, enabled) }
        if (enabled) visit(context)
    }

    @Synchronized fun visit(context: Context) {
        if (!enabled(context)) return
        val day = LocalDate.now().toEpochDay()
        val store = prefs(context)
        val obsolete = store.all.keys.filter {
            val date = it.substringBefore('/').toLongOrNull()
            date != null && date < day - 34
        }
        store.edit {
            obsolete.forEach { remove(it) }
            putLong("$day/visit", 1)
        }
    }

    @Synchronized private fun add(context: Context, placement: String, metric: String, amount: Long) {
        if (!enabled(context)) return
        val store = prefs(context)
        val key = "${LocalDate.now().toEpochDay()}/$placement/$metric"
        val total = store.getLong(key, 0) + amount
        store.edit { putLong(key, total) }
    }

    fun impression(context: Context, placement: String) = add(context, placement, "views", 1)
    fun reward(context: Context, placement: String) = add(context, placement, "earned", 1)
    fun paid(context: Context, placement: String, value: AdValue) {
        reportTestPayment(placement, value)
        add(context, placement, "paid-${value.currencyCode}", value.valueMicros)
    }

    fun report(context: Context) = summarize(prefs(context).all.filterValues { it is Long }
        .mapValues { it.value as Long }, LocalDate.now().toEpochDay())

    internal fun summarize(data: Map<String, Long>, today: Long): String {
        val days = (today - 34..today).filter { data["$it/visit"] == 1L }
        val placements = data.keys.mapNotNull { it.split('/').takeIf { parts -> parts.size == 3 }?.get(1) }.toSortedSet()
        return buildString {
            appendLine("${days.size} active days in the last 35 days")
            for (slot in placements) {
                val totals = data.filterKeys { it.substringAfter('/').startsWith("$slot/") &&
                    it.substringBefore('/').toLong() in today - 34..today }
                    .entries.groupBy { it.key.substringAfterLast('/') }.mapValues { it.value.sumOf { entry -> entry.value } }
                val views = totals["views"] ?: 0L
                appendLine("\n$slot · $views impressions")
                if (slot.startsWith("Reward") && views > 0) {
                    val earned = totals["earned"] ?: 0
                    appendLine("$earned earned · ${100 * earned / views}% completion")
                }
                totals.filterKeys { it.startsWith("paid-") }.forEach { (currency, micros) ->
                    appendLine("${currency.removePrefix("paid-")} ${BigDecimal.valueOf(micros, 6).toPlainString()} estimated")
                }
            }
            for (lag in listOf(1, 7)) {
                val eligible = days.filter { it + lag <= today }
                val groups = eligible.partition { day -> data.keys.any { it.startsWith("$day/") && it.endsWith("/views") } }
                fun rate(group: List<Long>) = if (group.isEmpty()) "—" else "${group.count { it + lag in days }}/${group.size}"
                appendLine("\nReturn after $lag day(s)\nAd days ${rate(groups.first)} · Other days ${rate(groups.second)}")
            }
        }.trim()
    }
}
