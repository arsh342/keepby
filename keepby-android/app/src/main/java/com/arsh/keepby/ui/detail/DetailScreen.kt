package com.arsh.keepby.ui.detail

import com.arsh.keepby.ui.components.KeepByDateDialog
import com.arsh.keepby.ui.components.screenEdges
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.arsh.keepby.ui.components.KeepByButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import com.arsh.keepby.ui.components.KeepBySecondaryButton
import com.arsh.keepby.ui.components.KeepByField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import com.arsh.keepby.ui.capture.DeadlineOptions
import com.arsh.keepby.ui.capture.ScheduleFields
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
import com.arsh.keepby.core.model.CaptureStatus
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.ui.components.ActionChipItem
import com.arsh.keepby.ui.components.ActionChipRow
import com.arsh.keepby.ui.components.CategoryTag
import com.arsh.keepby.ui.components.CountdownPill
import com.arsh.keepby.ui.components.EmptyStateView
import com.arsh.keepby.ui.components.BackButton
import com.arsh.keepby.ui.components.PageHeading
import com.arsh.keepby.ui.components.ThumbnailImage
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens

/**
 * Full Capture Detail screen.
 * Policy: ZERO banner ads here so Copy Code, Calendar, PDF export, and Delete actions remain unobstructed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    state: DetailUiState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSaveChanges: (CaptureEntity) -> Unit,
    onPromoteWarranty: () -> Unit,
    onAddToCalendar: (CaptureEntity) -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onExportPdfClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entity = state.entity
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showOcrText by remember { mutableStateOf(false) }

    if (state.isLoaded && entity == null) {
        EmptyStateView(
            title = stringResource(R.string.removed),
            primaryLabel = if (showBackButton) stringResource(R.string.cd_back) else null,
            onPrimaryClick = if (showBackButton) onBack else null,
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding(),
        )
        return
    }
    if (entity == null) return

    var title by rememberSaveable(entity.id) { mutableStateOf(entity.title) }
    var notes by rememberSaveable(entity.id) { mutableStateOf(entity.notes.orEmpty()) }
    var expiryMs by rememberSaveable(entity.id, entity.expiryEpochMs) { mutableStateOf(entity.expiryEpochMs) }
    var eventStart by rememberSaveable(entity.id, entity.eventStartEpochMs) { mutableStateOf(entity.eventStartEpochMs) }
    val manual = entity.ingestSource == com.arsh.keepby.core.model.IngestSource.MANUAL.name
    val category = runCatching { CaptureCategory.valueOf(entity.category) }.getOrDefault(CaptureCategory.RETURN_REFUND)
    var options by rememberSaveable(entity.id, entity.expiryEpochMs) {
        mutableStateOf(if (category.customAlert) DeadlineOptions.from(entity) else DeadlineOptions.defaults(category))
    }
    var couponCode by rememberSaveable(entity.id) { mutableStateOf(entity.codeValue.orEmpty()) }
    val status = runCatching { CaptureStatus.valueOf(entity.status) }.getOrDefault(CaptureStatus.ACTIVE)

    val edges = screenEdges()
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = edges.calculateTopPadding(), bottom = edges.calculateBottomPadding())
                .padding(horizontal = KeepByThemeTokens.pageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PageHeading(
                title = stringResource(R.string.details),
                leading = if (showBackButton) ({ BackButton(onBack) }) else null,
            )
            if (!manual) ThumbnailImage(
                path = entity.mediaPath.takeIf { entity.mimeType.startsWith("image/") } ?: entity.thumbnailPath,
                category = category,
                maxSidePx = 1280,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(MaterialTheme.shapes.large),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryTag(category = category)
                CountdownPill(
                    expiryEpochMs = expiryMs,
                    nowEpochMs = state.nowEpochMs,
                    category = category,
                    status = status,
                )
            }

            // Category-aware primary ActionChipRow (max 3 chips)
            val actionChips = buildList {
                if (category == CaptureCategory.EVENT_TICKET || entity.eventStartEpochMs != null) {
                    add(
                        ActionChipItem(
                            label = if (entity.calendarExported) "In Calendar" else stringResource(R.string.widget_calendar),
                            icon = KeepByIcons.CalendarAdd,
                            onClick = { onAddToCalendar(entity) },
                        ),
                    )
                }
                if (!entity.codeValue.isNullOrBlank()) {
                    add(
                        ActionChipItem(
                            label = stringResource(R.string.copy_code),
                            icon = KeepByIcons.CopyCode,
                            onClick = { onCopyCode(entity.codeValue) },
                        ),
                    )
                } else if (!entity.detectedUrl.isNullOrBlank()) {
                    add(
                        ActionChipItem(
                            label = stringResource(R.string.open_link),
                            icon = KeepByIcons.OpenInNew,
                            onClick = { onOpenUrl(entity.detectedUrl) },
                        ),
                    )
                }
                if (!category.customAlert) add(
                    ActionChipItem(
                        label = stringResource(R.string.claim_pdf),
                        icon = KeepByIcons.ExportPdf,
                        showRewardedIcon = true,
                        onClick = onExportPdfClick,
                    ),
                )
            }
            if (actionChips.isNotEmpty()) ActionChipRow(actions = actionChips)

            KeepByField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.title_field)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!manual) MetaRow(stringResource(R.string.vendor), entity.vendor ?: "Unknown")
                    if (!manual) MetaRow(
                        "Amount",
                        if (entity.amountMinor != null && entity.currencyCode != null) {
                            Formatters.formatMinorCurrency(entity.amountMinor, entity.currencyCode)
                        } else "Not detected",
                    )
                    if (!manual) MetaRow("Order / Invoice", entity.orderId ?: "—")
                    if (!manual) MetaRow("Serial / IMEI", entity.serialOrImei ?: "—")
                    if (!manual || entity.codeValue != null) MetaRow("Code / PNR", entity.codeValue ?: "—")
                    if (!manual) MetaRow("File size", Formatters.formatBytes(entity.fileSizeBytes))
                    MetaRow(stringResource(R.string.deadline), (eventStart ?: expiryMs)?.let {
                        if (manual && category == CaptureCategory.EVENT_TICKET) {
                            java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                                .format(java.util.Date(it))
                        } else Formatters.formatShortDate(it)
                    } ?: "Not set")
                }
            }

            KeepBySecondaryButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = KeepByThemeTokens.touchTarget),
            ) {
                Text(stringResource(R.string.adjust_date))
            }

            if (category.customAlert) {
                Surface(shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap)) {
                        if (category == CaptureCategory.COUPON) {
                            KeepByField(couponCode, { couponCode = it }, { Text(stringResource(R.string.coupon_code)) }, Modifier.fillMaxWidth(), singleLine = true)
                        }
                        ScheduleFields(category, options) { options = it }
                    }
                }
            } else if (category != CaptureCategory.WARRANTY) {
                KeepBySecondaryButton(
                    onClick = onPromoteWarranty,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = KeepByThemeTokens.touchTarget),
                ) {
                    Icon(KeepByIcons.ShieldWarranty, contentDescription = null)
                    Text("  " + stringResource(R.string.move_warranty))
                }
            }

            KeepByField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.notes)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            KeepByButton(
                enabled = options.valid(category),
                onClick = {
                    val base = if (category.customAlert) options.applyTo(entity, expiryMs) else entity
                    onSaveChanges(
                        base.copy(
                            codeValue = if (category == CaptureCategory.COUPON) couponCode.trim().ifBlank { null } else entity.codeValue,
                            title = title.trim().ifBlank { entity.title },
                            notes = notes.trim().ifBlank { null },
                            expiryEpochMs = expiryMs,
                            eventStartEpochMs = eventStart,
                        ),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = KeepByThemeTokens.touchTarget),
            ) {
                Text(stringResource(R.string.save_changes))
            }

            KeepBySecondaryButton(
                onClick = { showDeleteDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Icon(KeepByIcons.DeleteSweep, contentDescription = null)
                Text(stringResource(R.string.delete_item), Modifier.padding(start = 8.dp))
            }

            // Expandable raw OCR text
            if (!manual) Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable { showOcrText = !showOcrText },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = if (showOcrText) "Hide extracted OCR text" else "Show extracted OCR text",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    androidx.compose.animation.AnimatedVisibility(visible = showOcrText) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = entity.ocrText.ifBlank { "(No text extracted)" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDeleteDialog) {
        com.arsh.keepby.ui.components.DeleteConfirmation(entity.title, manual,
            onKeep = { showDeleteDialog = false },
            onDelete = {
                showDeleteDialog = false
                onDeleteConfirm()
            })
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = DeadlinePolicy.pickerDay(eventStart ?: expiryMs))
        KeepByDateDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { chosen ->
                            if (manual) {
                                expiryMs = DeadlinePolicy.moveManualDeadline(chosen, eventStart)
                                if (category == CaptureCategory.EVENT_TICKET) eventStart = expiryMs
                            } else {
                                val dates = DeadlinePolicy.pickedImportDates(chosen, category)
                                expiryMs = dates.expiry
                                eventStart = dates.eventStart
                            }
                        }
                        showDatePicker = false
                    },
                ) { Text(stringResource(R.string.set_date)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
