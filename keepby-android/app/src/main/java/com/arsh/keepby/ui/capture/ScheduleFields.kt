package com.arsh.keepby.ui.capture

import com.arsh.keepby.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.domain.reminder.RepeatUnit
import com.arsh.keepby.ui.components.unitLabel
import com.arsh.keepby.ui.components.scheduleLabel
import com.arsh.keepby.ui.components.KeepByField
import com.arsh.keepby.ui.components.KeepBySecondaryButton

// A half-width field needs room for the label, value and rounded insets.
@Composable
internal fun FieldPair(content: @Composable FlowRowScope.() -> Unit) {
    val gap = com.arsh.keepby.ui.theme.KeepByThemeTokens.sectionGap
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val minimum = 156.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = if (maxWidth >= minimum * 2 + gap) 2 else 1,
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
            content = content,
        )
    }
}

@Composable
internal fun ScheduleFields(category: CaptureCategory, value: DeadlineOptions, change: (DeadlineOptions) -> Unit) {
    if (category.tracksCost) {
        FieldPair {
            KeepByField(value.amount, { change(value.copy(amount = it)) },
                { Text(stringResource(R.string.amount)) }, Modifier.weight(1f), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            KeepByField(value.currency, { change(value.copy(currency = it.trim().uppercase())) },
                { Text(stringResource(R.string.currency)) }, Modifier.weight(1f), singleLine = true)
        }
        if (value.amount.isNotBlank() && value.minor == null) {
            Text(stringResource(R.string.amount_error), color = MaterialTheme.colorScheme.error)
        }
    }
    if (category.canRepeat) {
        ChoiceRow(stringResource(R.string.repeat_label), value.unit, listOf(null to stringResource(R.string.never)) + RepeatUnit.entries.map {
            it to when (it) {
                RepeatUnit.DAY -> stringResource(R.string.daily)
                RepeatUnit.WEEK -> stringResource(R.string.weekly)
                RepeatUnit.MONTH -> stringResource(R.string.monthly)
                RepeatUnit.YEAR -> stringResource(R.string.yearly)
            }
        }, value.interval.toIntOrNull()?.takeIf { it > 1 && value.unit != null }?.let {
            value.unit?.scheduleLabel(it)
        }) { change(value.copy(unit = it, interval = "1")) }
        if (value.unit != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KeepByField(value.interval, { if (it.all(Char::isDigit)) change(value.copy(interval = it)) },
                    { Text(stringResource(R.string.every)) }, Modifier.width(104.dp), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Text(value.unit.unitLabel(value.interval == "1"))
            }
            val valid = value.interval.toIntOrNull() in 1..365
            Text(if (valid) stringResource(R.string.auto_update) else stringResource(R.string.interval_error),
                style = MaterialTheme.typography.bodyMedium,
                color = if (valid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
        }
    }
    ChoiceRow(stringResource(R.string.alert), value.lead, listOf(-1 to stringResource(R.string.off), 0 to stringResource(R.string.same_day), 1 to stringResource(R.string.before_day),
        2 to stringResource(R.string.before_two), 3 to stringResource(R.string.before_three), 7 to stringResource(R.string.before_week), 14 to stringResource(R.string.before_weeks))) {
        change(value.copy(lead = it))
    }
}

@Composable
internal fun <T> ChoiceRow(label: String, selected: T, choices: List<Pair<T, String>>, summary: String? = null, enabled: Boolean = true, select: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        KeepBySecondaryButton(enabled = enabled, onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(label)
            Spacer(Modifier.width(12.dp))
            Text((summary ?: choices.first { it.first == selected }.second) + "  ▾", Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        DropdownMenu(
            expanded = open && enabled,
            onDismissRequest = { open = false },
            modifier = Modifier.width(maxWidth),
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            choices.forEach { (choice, text) ->
                DropdownMenuItem(text = { Text(text, color = if (choice == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }, onClick = { select(choice); open = false })
            }
        }
    }
}
