package com.arsh.keepby.ui.capture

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PageHeading("Quick add", leading = { BackButton(onBack, enabled = !busy) })
            ChoiceRow("Category", category, CaptureCategory.entries.map { it to it.displayLabel },
                enabled = !busy) { category = it }
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (category.customAlert) {
                        Text(when (category) {
                            CaptureCategory.BILL -> "Bill due date"
                            CaptureCategory.SUBSCRIPTION -> "Subscription renewal"
                            CaptureCategory.COUPON -> "Coupon expiry"
                            else -> "Reminder"
                        }, style = MaterialTheme.typography.titleLarge)
                    }
                    KeepByField(title, { title = it }, { Text("Title") }, Modifier.fillMaxWidth(), singleLine = true)
                    if (category.acceptsCode) {
                        KeepByField(code, { code = it }, { Text("Code (optional)") }, Modifier.fillMaxWidth(), singleLine = true)
                    }
                    KeepBySecondaryButton({ pickingDay = true }, Modifier.fillMaxWidth(), enabled = !busy) {
                        Icon(KeepByIcons.CalendarAdd, null)
                        Spacer(Modifier.width(8.dp))
                        Text(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)))
                    }
                    if (category == CaptureCategory.EVENT_TICKET) {
                        KeepBySecondaryButton({ pickingTime = true }, Modifier.fillMaxWidth(), enabled = !busy) {
                            Text("Starts at " + time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)))
                        }
                    } else if (category.customAlert) {
                        ScheduleFields(category, options) { options = it }
                    } else {
                        Text("Valid through the end of this day.", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (state == SaveState.Failed || state == SaveState.Past) {
                Text(if (state == SaveState.Past) "Choose a future deadline." else "Couldn’t save. Please try again.",
                    color = MaterialTheme.colorScheme.error)
            }
            KeepByButton(
                onClick = { onSave(ManualEntry(title, category, date, time, code, options)) },
                enabled = title.isNotBlank() && options.valid(category) && !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (busy) "Saving…" else "Save deadline") }
        }
    }
    if (pickingDay) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickingDay = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { day = it / 86_400_000L }
                    pickingDay = false
                }, enabled = picker.selectedDateMillis != null) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { pickingDay = false }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
    if (pickingTime) {
        val picker = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("Event start") },
            text = { TimeInput(picker) },
            confirmButton = { TextButton(onClick = {
                minutes = picker.hour * 60 + picker.minute
                pickingTime = false
            }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } },
        )
    }
}
