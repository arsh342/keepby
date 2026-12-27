package com.arsh.keepby.ui.settings

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import com.arsh.keepby.ui.components.DialogAction
import com.arsh.keepby.ui.components.KeepByDialog
import com.arsh.keepby.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import com.arsh.keepby.ui.components.KeepByButton
import com.arsh.keepby.ui.components.KeepBySegments
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.arsh.keepby.ui.components.KeepBySecondaryButton
import com.arsh.keepby.ui.components.KeepByField
import androidx.compose.material3.Surface
import com.arsh.keepby.ui.components.SwitchRow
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
    onReminderOptions: (Int, Int, Int) -> Unit,
    onSetDigestEnabled: (Boolean) -> Unit,
    onSetDigestTime: (Int, Int) -> Unit,
    onRequestAddCustomRule: (name: String, returnDays: Int, warrantyMonths: Int) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSyncRules: () -> Unit,
    onOpenPrivacyOptions: () -> Unit,
    modifier: Modifier = Modifier,
    automationControls: (@Composable () -> Unit)? = null,
) {
    var showTime by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showAddRuleDialog by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val feedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val preferences: LazyListScope.() -> Unit = {
        item {
            SettingSegments(
                stringResource(R.string.theme),
                listOf("system" to stringResource(R.string.system), "light" to stringResource(R.string.light), "dark" to stringResource(R.string.dark)),
                state.prefs.themeMode, onSetThemeMode,
            )
        }
        item {
            SettingSegments(
                stringResource(R.string.default_returns), listOf(7, 14, 30, 60).map { it to stringResource(R.string.days_short, it) },
                state.prefs.defaultReturnDays, onSetReturnDays,
            )
        }
        item {
            SettingSegments(
                stringResource(R.string.default_warranty), listOf(6, 12, 24, 36).map { it to stringResource(R.string.months_short, it) },
                state.prefs.defaultWarrantyMonths, onSetWarrantyMonths,
            )
        }
        item {
            SectionCard(stringResource(R.string.privacy_home)) {
                SwitchRow(stringResource(R.string.app_lock), state.prefs.appLockEnabled,
                    stringResource(R.string.lock_summary), onAppLock)
                Spacer(Modifier.height(12.dp))
                com.arsh.keepby.widget.WidgetControls(context)
            }
        }
        if (automationControls != null) item { SectionCard(stringResource(R.string.automation), automationControls) }
        item {
            SectionCard(stringResource(R.string.notifications)) {
                NotificationStatus(notificationHelper, state.prefs.digestEnabled || state.prefs.weeklyDay != 0, onNotificationsRestored)
                SwitchRow(stringResource(R.string.daily_summary), state.prefs.digestEnabled, change = onSetDigestEnabled)
                val prefs = state.prefs
                val days = java.time.DayOfWeek.values().map {
                    it.value to it.getDisplayName(java.time.format.TextStyle.FULL, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])
                }
                com.arsh.keepby.ui.capture.ChoiceRow(stringResource(R.string.weekly_outlook), prefs.weeklyDay,
                    listOf(0 to stringResource(R.string.off)) + days) { onReminderOptions(it, prefs.warrantyLead, prefs.snoozeHours) }
                Spacer(Modifier.height(8.dp))
                com.arsh.keepby.ui.capture.ChoiceRow(stringResource(R.string.warranty_alert), prefs.warrantyLead,
                    listOf(0 to stringResource(R.string.off), 7 to pluralStringResource(R.plurals.days_before, 7, 7), 14 to pluralStringResource(R.plurals.days_before, 14, 14), 30 to pluralStringResource(R.plurals.days_before, 30, 30))) {
                    onReminderOptions(prefs.weeklyDay, it, prefs.snoozeHours)
                }
                Spacer(Modifier.height(8.dp))
                com.arsh.keepby.ui.capture.ChoiceRow(stringResource(R.string.snooze), prefs.snoozeHours,
                    listOf(1 to pluralStringResource(R.plurals.hours, 1, 1), 3 to pluralStringResource(R.plurals.hours, 3, 3), 6 to pluralStringResource(R.plurals.hours, 6, 6))) {
                    onReminderOptions(prefs.weeklyDay, prefs.warrantyLead, it)
                }
                androidx.compose.animation.AnimatedVisibility(visible = prefs.digestEnabled || prefs.weeklyDay != 0) {
                    val hour = state.prefs.digestHour
                    val minute = state.prefs.digestMinute
                    val time = java.time.LocalTime.of(hour, minute)
                    val format = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
                    Surface(
                        onClick = {
                            feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick)
                            showTime = true
                        },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(KeepByIcons.Snooze, null, Modifier.size(22.dp))
                            Text(stringResource(R.string.digest_time), Modifier.weight(1f).padding(start = 12.dp))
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
            SectionCard(stringResource(R.string.rule_count, state.retailerRules.size)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KeepByButton(
                        onClick = { showAddRuleDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = KeepByThemeTokens.touchTarget),
                    ) {
                        Icon(KeepByIcons.Add, contentDescription = null)
                        Text(" " + stringResource(R.string.rule_action))
                    }
                    KeepBySecondaryButton(
                        onClick = onSyncRules,
                        enabled = !state.isSyncing,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = KeepByThemeTokens.touchTarget),
                    ) {
                        Icon(KeepByIcons.Refresh, contentDescription = null)
                        Text(" " + stringResource(R.string.sync_rules))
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
        item {
            SectionCard(stringResource(R.string.about)) {
                KeepBySecondaryButton(onClick = { PlayFeedback.share(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.share_app))
                }
            }
        }
        item { SectionCard(stringResource(R.string.diagnostics)) { LocalReport() } }
        item { SectionCard(stringResource(R.string.backup)) { backupControls() } }
        item {
            SectionCard(stringResource(R.string.privacy_data)) {
                Text(
                    text = "Receipts stay on this device unless exported.",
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
                ) { Text(stringResource(R.string.policy)) }
                if (isPrivacyOptionsRequired) {
                    Spacer(modifier = Modifier.height(8.dp))
                    KeepBySecondaryButton(
                        onClick = onOpenPrivacyOptions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = KeepByThemeTokens.touchTarget),
                    ) {
                        Text(stringResource(R.string.ad_options))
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
        val spacing = Arrangement.spacedBy(KeepByThemeTokens.sectionGap)
        if (split) {
            Column(verticalArrangement = spacing, modifier = Modifier.padding(top = edges.calculateTopPadding() + 12.dp)) {
                PageHeading(stringResource(R.string.nav_settings), root = true)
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
                item { PageHeading(stringResource(R.string.nav_settings), root = true) }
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
        KeepByDialog(
            onDismissRequest = { showAddRuleDialog = false },
            title = { Text(stringResource(R.string.add_rule)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(focus) { focus.requestFocus() }
                    KeepByField(
                        modifier = Modifier.focusRequester(focus),
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.store_name)) },
                        singleLine = true,
                    )
                    KeepByField(
                        value = returnDays,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        onValueChange = { returnDays = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.window_days)) },
                        singleLine = true,
                    )
                    KeepByField(
                        value = warrantyMonths,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        onValueChange = { warrantyMonths = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.warranty_months)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                DialogAction(
                    onClick = {
                        onRequestAddCustomRule(
                            name,
                            returnDays.toIntOrNull() ?: 14,
                            warrantyMonths.toIntOrNull() ?: 12,
                        )
                        showAddRuleDialog = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                DialogAction(onClick = { showAddRuleDialog = false }) { Text(stringResource(R.string.cancel)) }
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
    KeepByDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.digest_time)) },
        text = { androidx.compose.material3.TimeInput(state = time) },
        dismissButton = { DialogAction(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = { DialogAction(onClick = { onSet(time.hour, time.minute) }) { Text(stringResource(R.string.set_time)) } },
    )
}
