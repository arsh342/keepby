package com.arsh.keepby.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.arsh.keepby.ui.components.SwitchRow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.arsh.keepby.BuildConfig
import com.arsh.keepby.ads.PlacementReport

@Composable
internal fun LocalReport() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(PlacementReport.enabled(context)) }
    var report by remember { mutableStateOf("") }
    SwitchRow("Track ad performance", enabled,
        "Stores ad counts, estimates and active days locally for 35 days. Turn off to erase.") {
        PlacementReport.enable(context, it)
        enabled = it
        report = ""
    }
    if (enabled) {
        TextButton(onClick = { report = if (report.isEmpty()) PlacementReport.report(context) else "" }) {
            Text(if (report.isEmpty()) "View report" else "Hide report")
        }
        if (report.isNotEmpty()) {
            if (BuildConfig.DEBUG) Text("Test ads only")
            Text(report, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
            Text("Based on eligible days on this device.",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
