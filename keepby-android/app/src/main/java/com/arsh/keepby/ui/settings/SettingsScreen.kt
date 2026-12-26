package com.arsh.keepby.ui.settings

import com.arsh.keepby.ui.components.screenEdges
import com.arsh.keepby.ui.components.PageHeading
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import com.arsh.keepby.ui.components.KeepByButton
import com.arsh.keepby.ui.components.KeepBySegments
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.arsh.keepby.ui.components.KeepBySecondaryButton
import com.arsh.keepby.ui.components.KeepByField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.arsh.keepby.BuildConfig
import com.arsh.keepby.ui.theme.KeepByIcons

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    isPrivacyOptionsRequired: Boolean,
    onAppLock: (Boolean) -> Unit,
    backupControls: @Composable () -> Unit,
    notificationHelper: com.arsh.keepby.domain.reminder.NotificationHelper,
    onNotificationsRestored: () -> Unit,
    onSetThemeMode: (String) -> Unit,
    onSetReturnDays: (Int) -> Unit,
    onSetWarrantyMonths: (Int) -> Unit,
    onSetDigestEnabled: (Boolean) -> Unit,
    onSetDigestTime: (Int, Int) -> Unit,
    onRequestAddCustomRule: (name: String, returnDays: Int, warrantyMonths: Int) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSyncRules: () -> Unit,
    onOpenPrivacyOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTime by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showAddRuleDialog by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val feedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val preferences: LazyListScope.() -> Unit = {
        item {
            SettingSegments(
                "Theme",
                listOf("system" to "System", "light" to "Light", "dark" to "Dark"),
                state.prefs.themeMode, onSetThemeMode,
            )
        }
        item {
            SettingSegments(
                "Default return window", listOf(7, 14, 30, 60).map { it to "$it d" },
                state.prefs.defaultReturnDays, onSetReturnDays,
            )
        }
        item {
            SettingSegments(
                "Default warranty duration", listOf(6, 12, 24, 36).map { it to "$it mo" },
                state.prefs.defaultWarrantyMonths, onSetWarrantyMonths,
            )
        }
        item {
            SectionCard("Privacy & home screen") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("App lock", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = state.prefs.appLockEnabled, onCheckedChange = onAppLock)
                }
                Text("Unlock KeepBy when you return. Reminder details and widget counts stay hidden.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                com.arsh.keepby.widget.WidgetControls(context)
            }
        }
        item {
            SectionCard("Notifications") {
                NotificationStatus(notificationHelper, state.prefs.digestEnabled, onNotificationsRestored)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Daily expiry summary", modifier = Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = state.prefs.digestEnabled,
                        onCheckedChange = { enabled ->
                            feedback.performHapticFeedback(if (enabled) androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOn else androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOff)
                            onSetDigestEnabled(enabled)
                        },
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = state.prefs.digestEnabled) {
                    val hour = state.prefs.digestHour
                    val minute = state.prefs.digestMinute
                    val time = java.time.LocalTime.of(hour, minute)
                    val format = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
                    Surface(
                        onClick = {
                            feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick)
                            showTime = true
                        },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(KeepByIcons.Snooze, null, Modifier.size(22.dp))
                            Text("Digest time", Modifier.weight(1f).padding(start = 12.dp))
                            Text(
                                time.format(java.time.format.DateTimeFormatter.ofPattern(format)),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
    val retailers: LazyListScope.() -> Unit = {
        item {
            SectionCard("Retailer return rules (${state.retailerRules.size})") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KeepByButton(
                        onClick = { showAddRuleDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(KeepByIcons.Add, contentDescription = null)
                        Text(" Add rule")
                    }
                    KeepBySecondaryButton(
                        onClick = onSyncRules,
                        enabled = !state.isSyncing,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(KeepByIcons.Refresh, contentDescription = null)
                        Text(" Sync")
                    }
                }
                state.syncStatus?.let { status ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                state.retailerRules.forEachIndexed { index, rule ->
                    if (index > 0) androidx.compose.material3.HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rule.displayName + if (rule.isUserOverride) " (Custom)" else "",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = buildList {
                                    if (rule.returnDays > 0) add("${rule.returnDays}-day returns")
                                    if (rule.warrantyMonths > 0) add("${rule.warrantyMonths}-month warranty")
                                }.joinToString(" · ").ifBlank { "No default period" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (rule.isUserOverride) {
                            IconButton(onClick = { onDeleteRule(rule.merchantKey) }) {
                                Icon(KeepByIcons.DeleteSweep, contentDescription = "Delete custom rule")
                            }
                        }
                    }
                }
            }
        }
    }
    val privacy: LazyListScope.() -> Unit = {
        item { SectionCard("Vault backup") { backupControls() } }
        item {
            SectionCard("Privacy and data") {
                Text(
                    text = "Your receipts stay on this device unless you export them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                KeepBySecondaryButton(
                    onClick = {
                        try {
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, BuildConfig.PRIVACY_URL.toUri()))
                        } catch (_: android.content.ActivityNotFoundException) {
                            android.widget.Toast.makeText(context, "No browser available", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Privacy policy") }
                if (isPrivacyOptionsRequired) {
                    Spacer(modifier = Modifier.height(8.dp))
                    KeepBySecondaryButton(
                        onClick = onOpenPrivacyOptions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Ad privacy options")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "KeepBy ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    val edges = screenEdges()
    BoxWithConstraints(modifier = modifier.fillMaxSize().padding(horizontal = KeepByThemeTokens.pageMargin)) {
        val split = maxWidth >= 620.dp && maxHeight >= 460.dp
        val spacing = Arrangement.spacedBy(14.dp)
        if (split) {
            Column(verticalArrangement = spacing, modifier = Modifier.padding(top = edges.calculateTopPadding() + 12.dp)) {
                PageHeading("Settings", root = true)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = edges.calculateBottomPadding() + 24.dp),
                        verticalArrangement = spacing,
                    ) {
                        preferences()
                        privacy()
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = edges.calculateBottomPadding() + 288.dp),
                        content = retailers,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = edges.calculateTopPadding() + 12.dp, bottom = edges.calculateBottomPadding() + 96.dp),
                verticalArrangement = spacing,
            ) {
                item { PageHeading("Settings", root = true) }
                preferences()
                privacy()
                retailers()
            }
        }
    }

    if (showTime) {
        DigestTimeDialog(
            hour = state.prefs.digestHour,
            minute = state.prefs.digestMinute,
            onDismiss = { showTime = false },
            onSet = { h, m ->
                onSetDigestTime(h, m)
                showTime = false
            },
        )
    }

    if (showAddRuleDialog) {
        var name by remember { mutableStateOf("") }
        var returnDays by remember { mutableStateOf("30") }
        var warrantyMonths by remember { mutableStateOf("12") }
        AlertDialog(
            onDismissRequest = { showAddRuleDialog = false },
            title = { Text("Add store rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeepByField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Store name") },
                        singleLine = true,
                    )
                    KeepByField(
                        value = returnDays,
                        onValueChange = { returnDays = it.filter(Char::isDigit) },
                        label = { Text("Return window (days)") },
                        singleLine = true,
                    )
                    KeepByField(
                        value = warrantyMonths,
                        onValueChange = { warrantyMonths = it.filter(Char::isDigit) },
                        label = { Text("Warranty (months)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                KeepByButton(
                    onClick = {
                        onRequestAddCustomRule(
                            name,
                            returnDays.toIntOrNull() ?: 14,
                            warrantyMonths.toIntOrNull() ?: 12,
                        )
                        showAddRuleDialog = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = {
                KeepBySecondaryButton(onClick = { showAddRuleDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun <T> SettingSegments(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
        )
        KeepBySegments(options, selected, onSelect)
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    // One UI grouped block: small variant section title above a flat
    // 28dp surface block (no border/elevation).
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                content()
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DigestTimeDialog(
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onSet: (Int, Int) -> Unit,
) {
    val time = androidx.compose.material3.rememberTimePickerState(
        initialHour = hour,
        initialMinute = minute,
        is24Hour = android.text.format.DateFormat.is24HourFormat(androidx.compose.ui.platform.LocalContext.current),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Digest time") },
        text = { androidx.compose.material3.TimeInput(state = time) },
        containerColor = MaterialTheme.colorScheme.surface,
        dismissButton = { KeepBySecondaryButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = { KeepByButton(onClick = { onSet(time.hour, time.minute) }) { Text("Set time") } },
    )
}
