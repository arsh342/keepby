package com.arsh.keepby.ui.capture

import com.arsh.keepby.ui.components.KeepByDateDialog
import com.arsh.keepby.ui.components.KeepByDialog
import com.arsh.keepby.ui.components.labelRes
import com.arsh.keepby.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.ui.components.*
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickAddScreen(
    state: SaveState,
    onSave: (ManualEntry) -> Unit,
    initialDay: Long?,
    initialCategory: CaptureCategory = CaptureCategory.RETURN_REFUND,
    onBack: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var options by rememberSaveable(category) { mutableStateOf(DeadlineOptions.defaults(category)) }
    var day by rememberSaveable { mutableLongStateOf(initialDay ?: LocalDate.now().plusDays(1).toEpochDay()) }
    var minutes by rememberSaveable { mutableIntStateOf(12 * 60) }
    var pickingDay by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(day)
    val time = LocalTime.of(minutes / 60, minutes % 60)
    val busy = state == SaveState.Saving || state == SaveState.Saved
    BackHandler(enabled = busy) {}
    val edges = screenEdges()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(top = edges.calculateTopPadding() + 12.dp, bottom = edges.calculateBottomPadding() + 24.dp)
                .padding(horizontal = KeepByThemeTokens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap),
        ) {
            PageHeading(stringResource(R.string.quick_add), leading = { BackButton(onBack, enabled = !busy) })
            ChoiceRow(stringResource(R.string.category), category, CaptureCategory.entries.map { it to stringResource(it.labelRes) },
                enabled = !busy) { category = it }
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap)) {
                    if (category.customAlert) {
                        Text(when (category) {
                            CaptureCategory.BILL -> stringResource(R.string.bill_due)
                            CaptureCategory.SUBSCRIPTION -> stringResource(R.string.subscription_due)
                            CaptureCategory.COUPON -> stringResource(R.string.coupon_due)
                            else -> stringResource(R.string.cat_reminder)
                        }, style = MaterialTheme.typography.titleLarge)
                    }
                    KeepByField(title, { title = it }, { Text(stringResource(R.string.title_field)) }, Modifier.fillMaxWidth(), singleLine = true)
                    if (category.acceptsCode) {
                        KeepByField(code, { code = it }, { Text(stringResource(R.string.optional_code)) }, Modifier.fillMaxWidth(), singleLine = true)
                    }
                    KeepBySecondaryButton({ pickingDay = true }, Modifier.fillMaxWidth(), enabled = !busy) {
                        Icon(KeepByIcons.CalendarAdd, null)
                        Spacer(Modifier.width(8.dp))
                        Text(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)))
                    }
                    if (category == CaptureCategory.EVENT_TICKET) {
                        KeepBySecondaryButton({ pickingTime = true }, Modifier.fillMaxWidth(), enabled = !busy) {
                            Text(stringResource(R.string.starts_at, time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))))
                        }
                    } else if (category.customAlert) {
                        ScheduleFields(category, options) { options = it }
                    }
                }
            }
            if (state == SaveState.Failed || state == SaveState.Past) {
                Text(if (state == SaveState.Past) stringResource(R.string.future_deadline) else stringResource(R.string.save_error),
                    color = MaterialTheme.colorScheme.error)
            }
            KeepByButton(
                onClick = { onSave(ManualEntry(title, category, date, time, code, options)) },
                enabled = title.isNotBlank() && options.valid(category) && !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (busy) stringResource(R.string.saving) else stringResource(R.string.save_deadline)) }
        }
    }
    if (pickingDay) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        KeepByDateDialog(
            state = picker,
            onDismissRequest = { pickingDay = false },
            confirmButton = {
                DialogAction(onClick = {
                    picker.selectedDateMillis?.let { day = it / 86_400_000L }
                    pickingDay = false
                }, enabled = picker.selectedDateMillis != null) { Text(stringResource(R.string.done)) }
            },
            dismissButton = { DialogAction(onClick = { pickingDay = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (pickingTime) {
        val picker = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute)
        KeepByDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text(stringResource(R.string.event_start)) },
            text = { TimeInput(picker) },
            confirmButton = { DialogAction(onClick = {
                minutes = picker.hour * 60 + picker.minute
                pickingTime = false
            }) { Text(stringResource(R.string.done)) } },
            dismissButton = { DialogAction(onClick = { pickingTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
