package com.arsh.keepby.ui.home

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
    onScan: () -> Unit,
    onImport: () -> Unit,
    onAdd: () -> Unit,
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
        contentPadding = PaddingValues(top = edges.calculateTopPadding() + 12.dp, bottom = edges.calculateBottomPadding() + if (sideTabs) 288.dp else 116.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = margin), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PageHeading(
                    title = "KeepBy", subtitle = today.format(dateFormat), root = true,
                    trailing = {
                        Row {
                            IconButton(onClick = onCalendar) { Icon(KeepByIcons.Calendar, "Monthly calendar") }
                            if (!sideTabs) IconButton(onClick = onSearch) { Icon(KeepByIcons.Search, "Search Vault") }
                        }
                    },
                )
                BoxWithConstraints {
                    val wide = maxWidth >= 700.dp
                    val actions: @Composable () -> Unit = {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val labels = listOf("Scan", "Import", "Quick add")
                            val icons = listOf(KeepByIcons.DocumentScan, KeepByIcons.PhotoLibrary, KeepByIcons.Add)
                            listOf(onScan, onImport, onAdd).forEachIndexed { index, action ->
                                val feedback = LocalHapticFeedback.current
                                Surface(
                                    onClick = { feedback.performHapticFeedback(HapticFeedbackType.ContextClick); action() },
                                    modifier = Modifier.weight(1f).heightIn(min = 88.dp),
                                    shape = MaterialTheme.shapes.large,
                                ) {
                                    Column(Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                                        Icon(icons[index], null, tint = MaterialTheme.colorScheme.primary)
                                        Text(labels[index], style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                    val week: @Composable () -> Unit = {
                        WeekCard(agenda, selected, onInsights) { selected = if (it == selected) null else it }
                    }
                    if (wide) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Box(Modifier.weight(1.25f)) { week() }
                            Box(Modifier.weight(1f)) { actions() }
                        }
                    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { week(); actions() }
                }
                if (cleanupCount > 0) {
                    Surface(onClick = onCleanup, shape = MaterialTheme.shapes.large,
                        color = KeepByThemeTokens.semantics.soon.container) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("$cleanupCount ready for review", Modifier.weight(1f), color = KeepByThemeTokens.semantics.soon.content)
                            Text("Cleanup ›", color = KeepByThemeTokens.semantics.soon.content)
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
                Text(day?.format(dateFormat) ?: "Upcoming", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { if (day == null) onVault() else selected = null }) {
                    Text(if (day == null) "Vault · ${agenda.saved}" else "Show all")
                }
            }
        }
        if (records.isEmpty()) {
            item { EmptyStateView(if (day == null) "No upcoming deadlines" else "No deadlines for this day") }
        } else {
            captureRows(records, agenda.now, null, onOpen, if (day == null) banner else null)
        }
    }
}

@Composable
internal fun StarterCard(onStart: (CaptureCategory) -> Unit) {
    val feedback = LocalHapticFeedback.current
    Surface(Modifier.fillMaxWidth().padding(horizontal = KeepByThemeTokens.pageMargin),
        shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("What’s coming up?", style = MaterialTheme.typography.titleLarge)
                Text("Start with a title and date. No receipt needed.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val shortcuts = listOf(
                CaptureCategory.RETURN_REFUND to "Return a purchase",
                CaptureCategory.BILL to "Track a bill",
                CaptureCategory.SUBSCRIPTION to "Remember a renewal",
            )
            val action: @Composable (Pair<CaptureCategory, String>, Modifier) -> Unit = { (category, label), modifier ->
                Surface(onClick = {
                    feedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onStart(category)
                }, modifier = modifier) {
                    Box(Modifier.heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, color = KeepByThemeTokens.link)
                    }
                }
            }
            BoxWithConstraints {
                val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f)
                if (maxWidth >= 680.dp) {
                    Column {
                        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = divider)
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
                            HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = divider)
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
            .padding(vertical = 16.dp)) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Next 7 days", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = onInsights, colors = ButtonDefaults.textButtonColors(
                    contentColor = KeepByColors.Paper, containerColor = KeepByColors.Paper.copy(alpha = 0.16f),
                )) { Text("Insights") }
            }
            AnimatedContent(count, label = "Deadline count") {
                val label = when (it) {
                    0 -> "Nothing due"
                    1 -> "1 deadline"
                    else -> "$it deadlines"
                }
                Text(label, Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.headlineMedium)
            }
            if (agenda.costs.isNotEmpty()) {
                Text("Bills & plans · " + agenda.costs.joinToString("  •  "), Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                val columns = if (maxWidth >= 336.dp) 7 else 4
                val cellWidth = maxWidth / columns
                Column {
                    agenda.days.chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            row.forEach { date ->
                                val active = selected == date.toEpochDay()
                                val due = agenda.deadlines[date].orEmpty().size
                                val label = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) + ", $due due"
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
