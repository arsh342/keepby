package com.arsh.keepby.ui.capture

import com.arsh.keepby.ui.components.KeepByDateDialog
import com.arsh.keepby.ui.components.labelRes
import com.arsh.keepby.ui.components.screenEdges
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.arsh.keepby.ui.components.DestructiveButton
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arsh.keepby.ui.components.KeepByButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.arsh.keepby.ui.components.KeepBySecondaryButton
import com.arsh.keepby.ui.components.KeepByField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.arsh.keepby.R
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureDraft
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.ui.components.EmptyStateView
import com.arsh.keepby.ui.components.BackButton
import com.arsh.keepby.ui.components.PageHeading
import com.arsh.keepby.ui.components.OcrLoadingOverlay
import com.arsh.keepby.ui.components.ThumbnailImage
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import kotlin.math.roundToLong

/**
 * Editable OCR Capture Review screen.
 * Policy: ZERO banner ads here to keep user correction and save paths completely clean.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun CaptureReviewScreen(
    onOptionsChanged: (String, DeadlineOptions) -> Unit,
    state: CaptureReviewUiState,
    onUpdateDraft: (String, (CaptureDraft) -> CaptureDraft) -> Unit,
    onDiscardDraft: (String) -> Unit,
    onSaveAll: () -> Unit,
    onCancelAll: () -> Unit,
    onPickMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.activity.compose.BackHandler(enabled = state.saving) {}
    var datePickerTarget by remember { mutableStateOf<Pair<String, Long?>?>(null) }

    val edges = screenEdges()
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            val count = state.drafts.size
            Box(Modifier.padding(top = edges.calculateTopPadding() + KeepByThemeTokens.pageMargin)
                .padding(horizontal = KeepByThemeTokens.pageMargin)) {
                PageHeading(
                    title = if (count > 1) "Review $count items" else "Review details",
                    leading = { BackButton(onCancelAll, enabled = !state.saving && !state.isProcessing) },
                )
            }
            state.errorMessage?.let { err ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KeepByThemeTokens.pageMargin, vertical = 8.dp),
                    color = KeepByThemeTokens.semantics.danger.container,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        text = err,
                        color = KeepByThemeTokens.semantics.danger.content,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (state.drafts.isEmpty() && !state.isProcessing) {
                EmptyStateView(
                    title = "Nothing to review",
                    body = "Choose a photo or PDF to get started.",
                    primaryLabel = "Import a file",
                    onPrimaryClick = onPickMore,
                    modifier = Modifier.weight(1f),
                )
            } else {
                val background = MaterialTheme.colorScheme.background
                val clear = background.copy(alpha = 0f)
                val gap = KeepByThemeTokens.sectionGap
                val density = LocalDensity.current
                var actionHeight by remember { mutableStateOf(0) }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = KeepByThemeTokens.pageMargin, end = KeepByThemeTokens.pageMargin,
                            top = gap, bottom = with(density) { actionHeight.toDp() } + gap,
                        ),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        items(state.drafts, key = { it.id }) { draft ->
                            DraftEditorCard(
                                draft = draft,
                                duplicate = state.duplicates[draft.id],
                                options = state.options[draft.id],
                                onOptionsChanged = { onOptionsChanged(draft.id, it) },
                                onUpdate = { transform -> onUpdateDraft(draft.id, transform) },
                                onPickExpiryDate = { datePickerTarget = draft.id to (draft.parsed.eventStartEpochMs ?: draft.parsed.expiryEpochMs) },
                                onDiscard = { onDiscardDraft(draft.id) },
                            )
                        }
                    }
                    Spacer(Modifier.fillMaxWidth().height(gap).background(Brush.verticalGradient(listOf(background, clear))))
                    Row(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .onSizeChanged { actionHeight = it.height }
                            .background(Brush.verticalGradient(0f to clear, .25f to background.copy(alpha = .9f), 1f to background))
                            .padding(bottom = if (WindowInsets.isImeVisible) 0.dp else edges.calculateBottomPadding())
                            .padding(horizontal = KeepByThemeTokens.pageMargin, vertical = gap),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DestructiveButton(onCancelAll, Modifier.weight(1f), enabled = !state.saving && !state.isProcessing) {
                            Text(stringResource(R.string.discard))
                        }
                        KeepByButton(onSaveAll, Modifier.weight(1.5f), enabled = state.canSave) {
                            Text(if (count > 1) "Save $count deadlines" else stringResource(R.string.save_deadline))
                        }
                    }
                }
            }
        }

        if (state.isProcessing || state.saving) {
            OcrLoadingOverlay(
                statusLabel = if (state.saving) "Saving deadlines…" else state.statusMessage,
                current = state.processedCount,
                total = state.totalCount,
            )
        }
    }

    datePickerTarget?.let { (draftId, initialMs) ->
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = DeadlinePolicy.pickerDay(initialMs))
        KeepByDateDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { chosen ->
                            onUpdateDraft(draftId) { d ->
                                val dates = DeadlinePolicy.pickedImportDates(chosen, d.parsed.category)
                                d.copy(manualDeadline = true, parsed = d.parsed.copy(
                                    expiryEpochMs = dates.expiry, eventStartEpochMs = dates.eventStart,
                                    verifiedDeadline = false, deadlineHint = null,
                                ))
                            }
                        }
                        datePickerTarget = null
                    },
                ) { Text(stringResource(R.string.set_date)) }
            },
            dismissButton = {
                TextButton(onClick = { datePickerTarget = null }) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DraftEditorCard(
    options: DeadlineOptions?,
    onOptionsChanged: (DeadlineOptions) -> Unit,
    draft: CaptureDraft,
    duplicate: String?,
    onUpdate: ((CaptureDraft) -> CaptureDraft) -> Unit,
    onPickExpiryDate: () -> Unit,
    onDiscard: () -> Unit,
) {
    val parsed = draft.parsed
    val s = KeepByThemeTokens.semantics
    var amountText by remember(draft.id, parsed.category) {
        mutableStateOf(
            parsed.amountMinor?.let { String.format(java.util.Locale.US, "%.2f", it / 100.0) } ?: ""
        )
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ThumbnailImage(
                    path = draft.thumbnailPath ?: draft.mediaPath.takeIf { draft.mimeType.startsWith("image/") },
                    category = parsed.category,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (parsed.confidence < 0.6f) "Needs quick check" else "Parsed on device",
                        style = MaterialTheme.typography.labelSmall,
                        color = s.neutral.content,
                    )
                    Text(
                        text = Formatters.formatBytes(draft.fileSizeBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDiscard) {
                    Icon(KeepByIcons.DeleteSweep, contentDescription = "Discard draft", tint = s.danger.content)
                }
            }

            if (duplicate != null) {
                Surface(color = s.neutral.container, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(duplicate, color = s.neutral.content, style = MaterialTheme.typography.titleMedium)
                        Text("Saving will keep both copies.", color = s.neutral.content)
                        TextButton(onClick = onDiscard) { Text("Discard this copy", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }

            ChoiceRow(stringResource(R.string.category), parsed.category,
                CaptureCategory.entries.filterNot { it == CaptureCategory.REMINDER && it != parsed.category }.map { it to stringResource(it.labelRes) }
            ) { category -> onUpdate { it.copy(parsed = it.parsed.copy(category = category)) } }

            KeepByField(
                value = parsed.title,
                onValueChange = { v -> onUpdate { d -> d.copy(parsed = d.parsed.copy(title = v)) } },
                label = { Text(stringResource(R.string.title_field)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            FieldPair {
                KeepByField(
                    value = parsed.vendor.orEmpty(),
                    onValueChange = { v -> onUpdate { d -> d.copy(parsed = d.parsed.copy(vendor = v)) } },
                    label = { Text(stringResource(R.string.vendor)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                if (options == null) KeepByField(
                    value = amountText,
                    onValueChange = { v ->
                        amountText = v
                        val minor = v.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() }?.let { (it * 100.0).roundToLong() }
                        onUpdate { d ->
                            d.copy(
                                parsed = d.parsed.copy(
                                    amountMinor = minor,
                                    currencyCode = d.parsed.currencyCode ?: DeadlineOptions.defaults(d.parsed.category).currency,
                                ),
                            )
                        }
                    },
                    label = { Text("Amount (${parsed.currencyCode ?: DeadlineOptions.defaults(parsed.category).currency})") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            KeepBySecondaryButton(
                onClick = onPickExpiryDate,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = KeepByThemeTokens.touchTarget),
            ) {
                Icon(KeepByIcons.CalendarAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.padding(start = 6.dp))
                Text(
                    "Deadline: ${(parsed.eventStartEpochMs ?: parsed.expiryEpochMs)?.let { Formatters.formatShortDate(it) } ?: stringResource(R.string.set_date)}",
                )
            }

            if (!draft.manualDeadline) parsed.deadlineHint?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (options != null) {
                if (parsed.expiryEpochMs == null) {
                    Text("Choose a deadline before saving.", color = MaterialTheme.colorScheme.error)
                }
                ScheduleFields(parsed.category, options, onOptionsChanged)
            }

            FieldPair {
                if (parsed.category != CaptureCategory.COUPON) KeepByField(
                    value = parsed.orderId.orEmpty(),
                    onValueChange = { v -> onUpdate { d -> d.copy(parsed = d.parsed.copy(orderId = v.ifBlank { null })) } },
                    label = { Text("Order / Invoice ID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                val extraLabel = when (parsed.category) {
                    CaptureCategory.WARRANTY -> "Serial / IMEI"
                    CaptureCategory.COUPON -> "Coupon code"
                    else -> "Code / PNR"
                }
                val extraValue = if (parsed.category == CaptureCategory.WARRANTY) parsed.serialOrImei.orEmpty() else parsed.codeValue.orEmpty()
                if (!parsed.category.tracksCost) KeepByField(
                    value = extraValue,
                    onValueChange = { v ->
                        val cleaned = v.ifBlank { null }
                        onUpdate { d ->
                            if (parsed.category == CaptureCategory.WARRANTY) {
                                d.copy(parsed = d.parsed.copy(serialOrImei = cleaned))
                            } else {
                                d.copy(parsed = d.parsed.copy(codeValue = cleaned))
                            }
                        }
                    },
                    label = { Text(extraLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            if (parsed.warnings.isNotEmpty()) {
                Text(
                    text = parsed.warnings.joinToString(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = s.neutral.content,
                )
            }
        }
    }
}
