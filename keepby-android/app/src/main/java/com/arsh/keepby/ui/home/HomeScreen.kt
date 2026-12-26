package com.arsh.keepby.ui.home

import com.arsh.keepby.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.arsh.keepby.domain.reminder.Agenda
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.arsh.keepby.ui.components.*
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.ui.theme.KeepByColors
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import androidx.compose.ui.platform.LocalConfiguration

@Composable
internal fun HomeScreen(
    agenda: Agenda?,
    cleanupCount: Int,
    sideTabs: Boolean,
    onStart: (CaptureCategory) -> Unit,
    onSearch: () -> Unit,
    onInsights: () -> Unit,
    onCalendar: () -> Unit,
    onVault: () -> Unit,
    onCleanup: () -> Unit,
    onOpen: (String) -> Unit,
    banner: (@Composable () -> Unit)?,
) {
    if (agenda == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val edges = screenEdges()
    val margin = KeepByThemeTokens.pageMargin
    val today = agenda.days.first()
    var selected by rememberSaveable(today.toEpochDay()) { mutableStateOf<Long?>(null) }
    val day = agenda.days.find { it.toEpochDay() == selected }
    val records = if (day == null) agenda.upcoming else agenda.deadlines[day].orEmpty()
    val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = edges.calculateTopPadding() + 12.dp, bottom = edges.calculateBottomPadding() + if (sideTabs) 288.dp else 152.dp),
        verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap),
    ) {
        item {
            Column(Modifier.padding(horizontal = margin), verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap)) {
                PageHeading(
                    title = "KeepBy", subtitle = today.format(dateFormat), root = true,
                    trailing = {
                        Row {
                            IconButton(onClick = onCalendar) { Icon(KeepByIcons.Calendar, stringResource(R.string.monthly_calendar)) }
                            if (!sideTabs) IconButton(onClick = onSearch) { Icon(KeepByIcons.Search, stringResource(R.string.search_vault)) }
                        }
                    },
                )
                WeekCard(agenda, selected, onInsights) { selected = if (it == selected) null else it }
                if (cleanupCount > 0) {
                    Surface(onClick = onCleanup, shape = MaterialTheme.shapes.large,
                        color = KeepByThemeTokens.semantics.soon.container) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(pluralStringResource(R.plurals.review_count, cleanupCount, cleanupCount), Modifier.weight(1f), color = KeepByThemeTokens.semantics.soon.content)
                            Text(stringResource(R.string.nav_triage) + " ›", color = KeepByThemeTokens.semantics.soon.content)
                        }
                    }
                }
            }
        }
        if (agenda.saved == 0 && day == null) {
            item { StarterCard(onStart) }
            return@LazyColumn
        }
        item {
            Row(Modifier.padding(horizontal = margin + 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(day?.format(dateFormat) ?: stringResource(R.string.upcoming), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { if (day == null) onVault() else selected = null }) {
                    Text(if (day == null) stringResource(R.string.nav_warranty) + " · ${agenda.saved}" else stringResource(R.string.show_all))
                }
            }
        }
        if (records.isEmpty()) {
            item { EmptyStateView(if (day == null) stringResource(R.string.no_upcoming) else stringResource(R.string.nothing_day)) }
        } else {
            captureRows(records, agenda.now, null, onOpen, if (day == null) banner else null, sideTabs = sideTabs)
        }
    }
}

@Composable
internal fun StarterCard(onStart: (CaptureCategory) -> Unit) {
    val feedback = LocalHapticFeedback.current
    Surface(Modifier.fillMaxWidth().padding(horizontal = KeepByThemeTokens.pageMargin),
        shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.starter_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.starter_hint),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val shortcuts = listOf(
                CaptureCategory.RETURN_REFUND to stringResource(R.string.return_action),
                CaptureCategory.BILL to stringResource(R.string.bill_action),
                CaptureCategory.SUBSCRIPTION to stringResource(R.string.renew_action),
            )
            val action: @Composable (Pair<CaptureCategory, String>, Modifier) -> Unit = { (category, label), modifier ->
                Surface(onClick = {
                    feedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onStart(category)
                }, modifier = modifier) {
                    Box(Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, color = KeepByThemeTokens.link)
                    }
                }
            }
            BoxWithConstraints {
                val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f)
                if (maxWidth >= 680.dp) {
                    Column {
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = divider)
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            shortcuts.forEachIndexed { index, pair ->
                                if (index > 0) VerticalDivider(Modifier.padding(vertical = 10.dp), color = divider)
                                action(pair, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                } else {
                    Column {
                        shortcuts.forEach { pair ->
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = divider)
                            action(pair, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekCard(agenda: Agenda, selected: Long?, onInsights: () -> Unit, onSelect: (Long) -> Unit) {
    val feedback = LocalHapticFeedback.current
    val count = agenda.weekCount
    Surface(shape = MaterialTheme.shapes.extraLarge, contentColor = KeepByColors.Paper) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(KeepByColors.InkBlue, KeepByColors.PrimaryLight)))
            .padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.week_name), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = onInsights, colors = ButtonDefaults.textButtonColors(
                    contentColor = KeepByColors.Paper, containerColor = KeepByColors.Paper.copy(alpha = 0.16f),
                )) { Text(stringResource(R.string.widget_insights)) }
            }
            AnimatedContent(count, label = "Deadline count") {
                val label = when (it) {
                    0 -> stringResource(R.string.nothing_due)
                    else -> pluralStringResource(R.plurals.deadline_count, it, it)
                }
                Text(label,
                    style = MaterialTheme.typography.headlineMedium)
            }
            if (agenda.costs.isNotEmpty()) {
                Text(stringResource(R.string.bill_plans) + " · " + agenda.costs.joinToString("  •  "),
                    style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 336.dp) 7 else 4
                val cellWidth = maxWidth / columns
                Column {
                    agenda.days.chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            row.forEach { date ->
                                val active = selected == date.toEpochDay()
                                val due = agenda.deadlines[date].orEmpty().size
                                val label = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) + ", " + pluralStringResource(R.plurals.due_count, due, due)
                                Surface(
                                    onClick = { feedback.performHapticFeedback(HapticFeedbackType.ContextClick); onSelect(date.toEpochDay()) },
                                    modifier = Modifier.width(cellWidth).semantics { contentDescription = label; this.selected = active },
                                    color = if (active) KeepByColors.Paper else if (date == agenda.days.first()) KeepByColors.Paper.copy(.18f) else Color.Transparent,
                                    contentColor = if (active) KeepByColors.InkBlue else KeepByColors.Paper,
                                    shape = CircleShape,
                                ) {
                                    Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelMedium)
                                        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium)
                                        Box(Modifier.size(5.dp).background(if (due > 0) LocalContentColor.current else Color.Transparent, CircleShape))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
