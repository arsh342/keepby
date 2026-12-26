package com.arsh.keepby.ui.settings

import com.arsh.keepby.ui.components.KeepByDialog
import com.arsh.keepby.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arsh.keepby.domain.automation.Automation
import com.arsh.keepby.domain.automation.CalendarExport
import com.arsh.keepby.domain.automation.Options
import com.arsh.keepby.ui.components.KeepBySecondaryButton
import com.arsh.keepby.ui.components.SwitchRow
import kotlinx.coroutines.*

@Composable
internal fun AutomationControls(auto: Automation) {
    val prefs by auto.store.data.collectAsStateWithLifecycle(emptyPreferences())
    val scope = rememberCoroutineScope()
    val folder = prefs[Options.folder]
    val pick = rememberLauncherForActivityResult(OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch { auto.folders.select(uri) }
    }
    val notifications = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        scope.launch { auto.store.edit { it[Options.reminders] = granted } }
    }
    SwitchRow(stringResource(R.string.auto_share), prefs[Options.shared] == true,
        stringResource(R.string.auto_share_hint)) { enabled ->
        scope.launch { auto.store.edit { it[Options.shared] = enabled } }
    }
    HorizontalDivider()
    SwitchRow(stringResource(R.string.auto_alert), prefs[Options.reminders] == true) { enabled ->
        if (enabled && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else scope.launch { auto.store.edit { it[Options.reminders] = enabled } }
    }
    HorizontalDivider()
    CalendarControl(auto, prefs[Options.calendar], prefs[Options.calendarError] == true)
    HorizontalDivider()
    Text(stringResource(R.string.watch), style = MaterialTheme.typography.bodyLarge)
    Caption(stringResource(R.string.watch_hint))
    if (folder != null) {
        Text(DocumentsContract.getTreeDocumentId(folder.toUri()).substringAfterLast(':'),
            style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeepBySecondaryButton(onClick = auto.folders::checkNow, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.check)) }
            KeepBySecondaryButton(onClick = { scope.launch { auto.folders.select(null) } },
                modifier = Modifier.weight(1f)) { Text(stringResource(R.string.stop)) }
        }
    } else {
        KeepBySecondaryButton(onClick = { pick.launch(null) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.choose_folder)) }
    }
    prefs[Options.status]?.let { Caption(it) }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CalendarControl(auto: Automation, selected: String?, failed: Boolean) {
    val scope = rememberCoroutineScope()
    var choices by remember { mutableStateOf<List<CalendarExport.Target>?>(null) }
    var label by remember(selected) { mutableStateOf<String?>(null) }
    var denied by remember { mutableStateOf(false) }
    fun choose(key: String?) {
        choices = null
        scope.launch {
            auto.store.edit {
                if (key == null) it.remove(Options.calendar) else it[Options.calendar] = key
                it.remove(Options.calendarError)
            }
        }
    }
    fun load(showPicker: Boolean) = scope.launch {
        val targets = withContext(Dispatchers.IO) { runCatching { auto.calendars.targets() }.getOrDefault(emptyList()) }
        label = targets.find { it.key == selected }?.label
        if (showPicker) choices = targets
    }
    LifecycleResumeEffect(selected) {
        val job = if (selected != null) load(false) else null
        onPauseOrDispose { job?.cancel() }
    }
    val request = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        denied = !auto.calendars.allowed()
        if (!denied) load(true)
    }
    fun pick() {
        if (auto.calendars.allowed()) load(true) else request.launch(auto.calendars.permissions)
    }
    SwitchRow(stringResource(R.string.auto_calendar), selected != null,
        stringResource(R.string.auto_calendar_hint)) {
        if (it) pick() else choose(null)
    }
    if (selected != null) {
        KeepBySecondaryButton(onClick = ::pick, modifier = Modifier.fillMaxWidth()) {
            Text(label ?: stringResource(R.string.reconnect))
        }
    }
    if (denied) Caption("Allow calendar access in Android settings.")
    if (failed) Caption("Export failed. Check access and reselect a calendar.")
    choices?.let { list ->
        KeepByDialog(onDismissRequest = { choices = null }, title = { Text(stringResource(R.string.choose_calendar)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (list.isEmpty()) Text("Add a writable calendar in Android settings.")
                    list.forEach { target ->
                        KeepBySecondaryButton(onClick = { choose(target.key) }, modifier = Modifier.fillMaxWidth()) {
                            Text(target.label)
                        }
                    }
                }
            }, confirmButton = { TextButton(onClick = { choices = null }) { Text(stringResource(R.string.cancel)) } })
    }
}
