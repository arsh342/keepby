package com.arsh.keepby.ui.vault

import com.arsh.keepby.ui.components.labelRes
import com.arsh.keepby.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.ui.components.*
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VaultScreen(
    state: VaultUiState,
    searchRequested: Boolean,
    sideTabs: Boolean,
    onSearchFocused: () -> Unit,
    searchFocused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    selectedCaptureId: String?,
    onQueryChanged: (String) -> Unit,
    onSelectCategory: (CaptureCategory?) -> Unit,
    onCaptureClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    adBanner: (@Composable () -> Unit)?,
) {
    val edges = screenEdges()
    val margin = KeepByThemeTokens.pageMargin
    val list = rememberLazyListState()
    val filtered = state.query.isNotBlank() || state.category != null
    DisposableEffect(Unit) { onDispose { onFocusChange(false) } }
    val browsing = !filtered && !searchFocused && !searchRequested && !WindowInsets.isImeVisible && selectedCaptureId == null
    LaunchedEffect(searchRequested) { if (searchRequested) list.scrollToItem(0) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(top = edges.calculateTopPadding() + 12.dp, bottom = edges.calculateBottomPadding() + if (sideTabs) 288.dp else 152.dp),
        verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap),
    ) {
        item(key = "vault-header") {
            val focus = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(searchRequested) {
                if (searchRequested) {
                    focus.requestFocus()
                    keyboard?.show()
                    onSearchFocused()
                }
            }
            Column(Modifier.padding(horizontal = margin), verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap)) {
                PageHeading(stringResource(R.string.nav_warranty), root = true)
                OutlinedTextField(
                    value = state.query, onValueChange = onQueryChanged,
                    modifier = Modifier.fillMaxWidth().onFocusChanged { onFocusChange(it.isFocused) }.focusRequester(focus),
                    singleLine = true, shape = MaterialTheme.shapes.large,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    placeholder = {
                        BoxWithConstraints {
                            val hint = stringResource(R.string.search_hint)
                            val style = MaterialTheme.typography.bodyLarge
                            val required = rememberTextMeasurer().measure(hint, style, softWrap = false).size.width
                            Text(
                                if (required <= constraints.maxWidth) hint else stringResource(R.string.search_vault),
                                style = style, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    leadingIcon = { Icon(KeepByIcons.Search, null) },
                    trailingIcon = if (state.query.isEmpty()) null else {
                        {
                            IconButton(onClick = { onQueryChanged("") }) {
                                Icon(KeepByIcons.Close, stringResource(R.string.cd_clear_search))
                            }
                        }
                    },
                )
                if (!WindowInsets.isImeVisible && state.query.isBlank() && state.records.isNotEmpty()) {
                    VaultCategories(state, onSelectCategory)
                } else if (state.category != null) {
                    TextButton(onClick = { onSelectCategory(null) }) {
                        Text(stringResource(R.string.clear_filters))
                    }
                }
                if (state.category == CaptureCategory.WARRANTY && state.items.isNotEmpty()) WarrantyTotals(state)
            }
        }
        if (state.loading && state.items.isEmpty()) return@LazyColumn
        if (state.items.isEmpty()) {
            item {
                EmptyStateView(
                    title = if (filtered) stringResource(R.string.no_results) else stringResource(R.string.empty_vault),
                    modifier = if (filtered || searchFocused) Modifier else Modifier.fillParentMaxHeight(.58f),
                    body = if (filtered) stringResource(R.string.search_again) else null,
                    primaryLabel = if (filtered) stringResource(R.string.clear_filters) else null,
                    onPrimaryClick = if (filtered) {
                        { onQueryChanged(""); onSelectCategory(null) }
                    } else null,
                )
            }
        } else {
            if (browsing && !state.loading && state.items.isNotEmpty() && adBanner != null) {
                item(key = "vault-banner", contentType = "banner") { adBanner() }
            }
            item(key = "vault-count") {
                Text(
                    androidx.compose.ui.res.pluralStringResource(R.plurals.saved_count, state.items.size, state.items.size),
                    modifier = Modifier.padding(horizontal = margin + 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            captureRows(state.items, state.now, selectedCaptureId, onCaptureClick, null, sideTabs = sideTabs)
        }
    }
}

@Composable
private fun VaultCategories(state: VaultUiState, onSelect: (CaptureCategory?) -> Unit) {
    val feedback = LocalHapticFeedback.current
    BoxWithConstraints {
        val labels = CaptureCategory.entries.map { category ->
            stringResource(if (category == CaptureCategory.TEMP_CODE) R.string.code else category.labelRes)
        }
        val measurer = rememberTextMeasurer(cacheSize = 16)
        val labelStyle = MaterialTheme.typography.labelLarge
        val countStyle = MaterialTheme.typography.titleMedium
        val density = LocalDensity.current
        val gap = 8.dp
        val cellWidth = CaptureCategory.entries.maxOf { category ->
            val label = measurer.measure(labels[category.ordinal], labelStyle, softWrap = false).size.width
            val count = state.counts[category]?.let { measurer.measure(it.toString(), countStyle).size.width }
            // Two 12 dp insets, one 20 dp icon and a gap between each element.
            with(density) { 44.dp + gap + label.toDp() + (count?.let { gap + it.toDp() } ?: 0.dp) }
        }.coerceAtLeast(140.dp)
        val columns = when {
            maxWidth >= cellWidth * 4 + gap * 3 -> 4
            maxWidth >= cellWidth * 2 + gap -> 2
            else -> 1
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CaptureCategory.entries.chunked(columns).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { category ->
                        val active = state.category == category
                        val tone = if (active) KeepByThemeTokens.semantics.accent else KeepByThemeTokens.semantics.neutral
                        val fill by androidx.compose.animation.animateColorAsState(
                            if (active) tone.container else MaterialTheme.colorScheme.surface,
                            label = "Category selection",
                        )
                        Surface(
                            onClick = {
                                feedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                onSelect(if (active) null else category)
                            },
                            modifier = Modifier.weight(1f).semantics { selected = active },
                            shape = androidx.compose.foundation.shape.CircleShape,
                            border = if (active) BorderStroke(2.dp, tone.content) else null,
                            color = fill, contentColor = if (active) tone.content else MaterialTheme.colorScheme.onSurface,
                        ) {
                            Row(Modifier.padding(12.dp).heightIn(min = 32.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(categoryIcon(category), null, Modifier.size(20.dp), tint = tone.content)
                                Text(labels[category.ordinal],
                                    Modifier.weight(1f), style = labelStyle)
                                state.counts[category]?.let {
                                    Text(it.toString(), style = countStyle, color = tone.content)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarrantyTotals(state: VaultUiState) {
    val totals = state.items.filter { it.amountMinor != null && !it.currencyCode.isNullOrBlank() }
        .groupBy { requireNotNull(it.currencyCode) }.toSortedMap()
        .map { (currency, rows) -> Formatters.formatMinorCurrency(rows.sumOf { it.amountMinor ?: 0L }, currency) }
    val soon = state.items.count { it.expiryEpochMs?.let { ms -> ms in state.now..(state.now + 14 * 86_400_000L) } == true }
    Text((listOf("$soon ending within 14 days") + totals).joinToString(" • "),
        Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium)
}
