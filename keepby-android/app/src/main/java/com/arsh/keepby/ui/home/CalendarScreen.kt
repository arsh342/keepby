package com.arsh.keepby.ui.home

import com.arsh.keepby.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.arsh.keepby.domain.reminder.occurrences
import com.arsh.keepby.domain.reminder.Agenda
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.ui.components.*
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields

internal fun calendarEntries(records: List<CaptureSummary>, month: YearMonth, zone: ZoneId) =
    datedEntries(records, month.atDay(1), month.atEndOfMonth(), zone)

internal fun datedEntries(records: List<CaptureSummary>, start: LocalDate, end: LocalDate, zone: ZoneId) =
    occurrences(records, start, end, zone)
        .mapNotNull { item ->
            val time = item.eventStartEpochMs ?: item.expiryEpochMs ?: return@mapNotNull null
            val date = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
            if (date in start..end) date to item else null
        }
        .sortedBy { (_, item) -> item.eventStartEpochMs ?: item.expiryEpochMs }
        .groupBy({ it.first }, { it.second })

@Composable
internal fun CalendarScreen(
    agenda: Agenda?,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAdd: (LocalDate) -> Unit,
) {
    if (agenda == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val today = agenda.days.first()
    var selectedDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val month = YearMonth.from(selected)
    val zone = ZoneId.systemDefault()
    val entries = remember(agenda.records, month, zone) { calendarEntries(agenda.records, month, zone) }
    val feedback = LocalHapticFeedback.current
    val edges = screenEdges()
    val margin = KeepByThemeTokens.pageMargin
    val locale = LocalConfiguration.current.locales[0]
    val choose: (LocalDate) -> Unit = {
        feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
        selectedDay = it.toEpochDay()
    }
    val calendar: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = margin), verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap)) {
            PageHeading(stringResource(R.string.widget_calendar), leading = { BackButton(onBack) },
                trailing = { TextButton(onClick = { choose(today) }) { Text(stringResource(R.string.today)) } })
            MonthGrid(today, selected, entries, choose)
        }
    }
    val rows = entries[selected].orEmpty()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        Row {
            val padding = PaddingValues(top = edges.calculateTopPadding() + 12.dp, bottom = edges.calculateBottomPadding() + 24.dp)
            if (wide) {
                LazyColumn(Modifier.weight(1f), contentPadding = padding) { item { calendar() } }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxHeight(),
                contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap),
            ) {
                if (!wide) item { calendar() }
                item {
                    Row(Modifier.padding(horizontal = margin + 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)),
                            Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        if (!selected.isBefore(today)) {
                            KeepBySecondaryButton(onClick = { onAdd(selected) }) {
                                Icon(KeepByIcons.Add, null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.add))
                            }
                        }
                    }
                }
                if (rows.isEmpty()) {
                    item { EmptyStateView(stringResource(R.string.nothing_day)) }
                } else {
                    captureRows(rows, agenda.now, null, onOpen, null)
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    today: LocalDate,
    selected: LocalDate,
    entries: Map<LocalDate, List<CaptureSummary>>,
    choose: (LocalDate) -> Unit,
) {
    val month = YearMonth.from(selected)
    val locale = LocalConfiguration.current.locales[0]
    val first = WeekFields.of(locale).firstDayOfWeek
    val offset = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
    Surface(shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { choose(selected.minusMonths(1)) }) {
                    Icon(KeepByIcons.ArrowBack, "Previous month")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedContent(month, label = "Calendar month") {
                        Text(it.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)), style = MaterialTheme.typography.titleLarge)
                    }
                    val count = entries.values.sumOf { it.size }
                    Text(pluralStringResource(R.plurals.deadline_count, count, count), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { choose(selected.plusMonths(1)) }) {
                    Icon(KeepByIcons.ArrowBack, "Next month", Modifier.rotate(180f))
                }
            }
            Row(Modifier.padding(vertical = 12.dp)) {
                repeat(7) { index ->
                    Text(first.plus(index.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                        Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
                Row {
                    repeat(7) { column ->
                        val day = week * 7 + column - offset + 1
                        if (day !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f))
                        else {
                            val date = month.atDay(day)
                            val records = entries[date].orEmpty()
                            val active = date == selected
                            val palette = MaterialTheme.colorScheme
                            val fill by animateColorAsState(when {
                                active -> palette.primary
                                date == today -> palette.primaryContainer
                                else -> Color.Transparent
                            }, label = "Day selection")
                            val label = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale))
                            Surface(
                                onClick = { choose(date) },
                                modifier = Modifier.weight(1f).semantics {
                                    contentDescription = "$label, ${records.size} due"
                                    this.selected = active
                                },
                                color = Color.Transparent,
                                contentColor = if (active) palette.onPrimary else palette.onSurface,
                                shape = CircleShape,
                            ) {
                                val dotColor = KeepByThemeTokens.link
                                Box(
                                    Modifier.fillMaxWidth().heightIn(min = KeepByThemeTokens.touchTarget)
                                        .drawBehind {
                                            // Draw the selection around the number, independent of the markers.
                                            val radius = minOf(size.width / 2, size.height / 2 - 6.dp.toPx())
                                            drawCircle(fill, radius.coerceAtLeast(0f))
                                            val dots = records.size.coerceAtMost(3)
                                            repeat(dots) { index ->
                                                val x = center.x + (index - (dots - 1) / 2f) * 6.dp.toPx()
                                                drawCircle(dotColor, 2.dp.toPx(), androidx.compose.ui.geometry.Offset(x, size.height - 3.dp.toPx()))
                                            }
                                        }.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(day.toString(), maxLines = 1, style = MaterialTheme.typography.titleMedium.copy(
                                        fontFeatureSettings = "tnum", letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified,
                                    ))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
