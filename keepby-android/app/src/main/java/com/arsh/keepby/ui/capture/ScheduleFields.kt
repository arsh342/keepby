package com.arsh.keepby.ui.capture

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
import com.arsh.keepby.ui.components.KeepByField
import com.arsh.keepby.ui.components.KeepBySecondaryButton

@Composable
internal fun ScheduleFields(category: CaptureCategory, value: DeadlineOptions, change: (DeadlineOptions) -> Unit) {
    if (category.tracksCost) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeepByField(value.amount, { change(value.copy(amount = it)) },
                { Text("Amount (optional)") }, Modifier.weight(1.7f), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            KeepByField(value.currency, { change(value.copy(currency = it.trim().uppercase())) },
                { Text("Currency") }, Modifier.weight(1f), singleLine = true)
        }
        if (value.amount.isNotBlank() && value.minor == null) {
            Text("Enter an amount and a currency code such as INR or USD.", color = MaterialTheme.colorScheme.error)
        }
    }
    if (category.canRepeat) {
        ChoiceRow("Repeat", value.unit, listOf(null to "Never") + RepeatUnit.entries.map {
            it to when (it) {
                RepeatUnit.DAY -> "Daily"
                RepeatUnit.WEEK -> "Weekly"
                RepeatUnit.MONTH -> "Monthly"
                RepeatUnit.YEAR -> "Yearly"
            }
        }, value.interval.toIntOrNull()?.takeIf { it > 1 && value.unit != null }?.let {
            "Every $it ${value.unit?.label?.lowercase()}s"
        }) { change(value.copy(unit = it, interval = "1")) }
        if (value.unit != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KeepByField(value.interval, { if (it.all(Char::isDigit)) change(value.copy(interval = it)) },
                    { Text("Every") }, Modifier.width(104.dp), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Text(value.unit.label.lowercase() + if (value.interval == "1") "" else "s")
            }
            val valid = value.interval.toIntOrNull() in 1..365
            Text(if (valid) "The date advances automatically after each deadline." else "Choose an interval from 1 to 365.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (valid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
        }
    }
    ChoiceRow("Alert", value.lead, listOf(-1 to "Off", 0 to "On the day", 1 to "1 day before",
        2 to "2 days before", 3 to "3 days before", 7 to "1 week before", 14 to "2 weeks before")) {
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
