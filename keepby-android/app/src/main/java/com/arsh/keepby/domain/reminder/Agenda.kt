package com.arsh.keepby.domain.reminder

import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.core.util.Formatters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class Agenda(
    val now: Long,
    val days: List<LocalDate>,
    val deadlines: Map<LocalDate, List<CaptureSummary>>,
    val records: List<CaptureSummary>,
) {
    val saved get() = records.size
    val weekCount = days.sumOf { deadlines[it].orEmpty().size }
    val upcoming = deadlines.values.flatten().distinctBy { it.id }
    val costs = days.flatMap { deadlines[it].orEmpty() }
        .filter { it.category.tracksCost && it.currencyCode != null && it.amountMinor != null }
        .groupBy { requireNotNull(it.currencyCode) }
        .toSortedMap()
        .map { (code, rows) -> Formatters.formatMinorCurrency(rows.sumOf { it.amountMinor ?: 0L }, code) }
}

internal fun agendaFor(records: List<CaptureSummary>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Agenda {
    fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val today = day(now)
    val end = today.plusDays(6)
    val upcoming = occurrences(records, today, end, zone, includeLater = true)
        .filter { (it.expiryEpochMs ?: Long.MIN_VALUE) >= now }
        .sortedBy { it.eventStartEpochMs ?: it.expiryEpochMs }
        .groupBy { day(it.eventStartEpochMs ?: requireNotNull(it.expiryEpochMs)) }
        .filterKeys { it >= today }
    return Agenda(now, List(7) { today.plusDays(it.toLong()) }, upcoming, records)
}

internal fun occurrences(
    records: List<CaptureSummary>,
    start: LocalDate,
    end: LocalDate,
    zone: ZoneId,
    includeLater: Boolean = false,
): List<CaptureSummary> = records.flatMap { record ->
    val rule = record.schedule
    if (rule == null) listOf(record) else buildList {
        var date = rule.onOrAfter(start)
        if (date > end && !includeLater) return@buildList
        do {
            add(record.copy(expiryEpochMs = DeadlinePolicy.manualDeadline(date, null, zone)))
            date = rule.onOrAfter(date.plusDays(1))
        } while (date <= end)
    }
}
