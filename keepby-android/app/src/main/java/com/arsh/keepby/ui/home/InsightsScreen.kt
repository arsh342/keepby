package com.arsh.keepby.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import com.arsh.keepby.core.model.CaptureCategory
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.data.repository.CaptureRepository
import com.arsh.keepby.ui.components.*
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields

internal class Review(records: List<CaptureSummary>, start: LocalDate, end: LocalDate, zone: ZoneId) {
    val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
    val exclusiveEnd = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val saved = records.count { it.createdAtEpochMs in from until exclusiveEnd }
    val days = datedEntries(records, start, end, zone)
    val count = days.values.sumOf { it.size }
    private val charges = days.values.flatten().filter { it.category.tracksCost }
    private val priced = charges.filter { it.amountMinor != null && !it.currencyCode.isNullOrBlank() }
    val missing = charges.size - priced.size
    private val currencies = priced.groupBy { requireNotNull(it.currencyCode) }.toSortedMap()
    val totals = currencies.mapValues { (_, items) -> items.sumOf { requireNotNull(it.amountMinor) } }
    val bills = currencies.mapValues { (_, items) ->
        items.filter { it.category == CaptureCategory.BILL }.sumOf { requireNotNull(it.amountMinor) }
    }
}

@Composable
internal fun InsightsScreen(agenda: Agenda?, repository: CaptureRepository, onBack: () -> Unit, onOpen: (String) -> Unit) {
    if (agenda == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val today = agenda.days.first()
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    var monthly by rememberSaveable { mutableStateOf(false) }
    var offset by rememberSaveable { mutableLongStateOf(0L) }
    val start = if (monthly) today.withDayOfMonth(1).plusMonths(offset)
        else today.with(WeekFields.of(locale).dayOfWeek(), 1L).plusWeeks(offset)
    val end = if (monthly) start.plusMonths(1).minusDays(1) else start.plusDays(6)
    val report = remember(agenda.records, start, end, zone) { Review(agenda.records, start, end, zone) }
    val feedback = LocalHapticFeedback.current
    fun move(value: Long) {
        feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
        offset = value
    }
    val margin = KeepByThemeTokens.pageMargin
    val edges = screenEdges()
    val padding = PaddingValues(top = edges.calculateTopPadding() + 12.dp, bottom = edges.calculateBottomPadding() + 24.dp)
    val range = if (monthly) start.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        else start.format(DateTimeFormatter.ofPattern("d MMM", locale)) + " – " +
            end.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
    val summary: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = margin), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PageHeading("Insights", leading = { BackButton(onBack) },
                trailing = { TextButton(onClick = { move(0) }) { Text("Today") } })
            KeepBySegments(listOf(false to "Weekly review", true to "Monthly recap"), monthly, {
                monthly = it
                offset = 0
            })
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { move(offset - 1) }) { Icon(KeepByIcons.ArrowBack, "Previous period") }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            AnimatedContent(range, label = "Review period") { Text(it, style = MaterialTheme.typography.titleMedium) }
                        }
                        IconButton(onClick = { move(offset + 1) }) { Icon(KeepByIcons.ArrowBack, "Next period", Modifier.rotate(180f)) }
                    }
                    if (report.totals.isNotEmpty() || report.missing > 0) {
                        Text("Scheduled costs", style = MaterialTheme.typography.labelLarge)
                    }
                    if (report.totals.isEmpty() && report.count > 0) {
                        Text(if (report.missing == 0) "No bills or subscriptions due" else "No amounts recorded",
                            Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    report.totals.forEach { (code, value) ->
                        val bills = report.bills.getValue(code)
                        Text("$code · ${Formatters.formatMinorCurrency(value, code, locale)}",
                            style = MaterialTheme.typography.headlineMedium)
                        val share by animateFloatAsState(if (value > 0) bills.toFloat() / value else 0f, label = "Bill share")
                        if (value > 0) LinearProgressIndicator(
                            progress = { share }, modifier = Modifier.fillMaxWidth().padding(8.dp),
                            color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.tertiary,
                        )
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                            Text("Bills\n${Formatters.formatMinorCurrency(bills, code, locale)}",
                                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text("Subscriptions\n${Formatters.formatMinorCurrency(value - bills, code, locale)}",
                                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (report.missing > 0) Text("Missing amount or currency · ${report.missing}")
                    if (report.count > 0) HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    if (report.count > 0 || report.saved > 0) {
                        Text("${report.count} due  ·  ${report.saved} saved", style = MaterialTheme.typography.titleMedium)
                    }
                    key(report.from, report.exclusiveEnd) {
                        val bytes by remember { repository.observeBytesBetween(report.from, report.exclusiveEnd) }
                            .collectAsStateWithLifecycle(initialValue = null)
                        bytes?.takeIf { it > 0 }?.let { Text("${Formatters.formatBytes(it)} freed in cleanup") }
                    }
                }
            }
            if (report.totals.isNotEmpty()) Text("Estimates use your current schedules. Payments aren’t tracked.",
                Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        Row {
            if (wide) LazyColumn(Modifier.weight(1f), contentPadding = padding) { item { summary() } }
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!wide) item { summary() }
                if (report.days.isEmpty()) item {
                    EmptyStateView(if (monthly) "No deadlines this month" else "No deadlines this week")
                }
                report.days.forEach { (date, rows) ->
                    item { Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)),
                        Modifier.padding(horizontal = margin + 8.dp), style = MaterialTheme.typography.titleMedium) }
                    captureRows(rows, agenda.now, null, onOpen, null, keyPrefix = "$date/")
                }
            }
        }
    }
}
