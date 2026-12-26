package com.arsh.keepby.ui.settings

import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.arsh.keepby.domain.reminder.NotificationHelper
import com.arsh.keepby.ui.components.KeepBySecondaryButton

@Composable
internal fun NotificationStatus(helper: NotificationHelper, digest: Boolean, onRestored: () -> Unit) {
    val context = LocalContext.current
    fun channels() = helper.channelEnabled(NotificationHelper.CHANNEL_DEADLINES) to
        helper.channelEnabled(NotificationHelper.CHANNEL_DIGEST)
    var enabled by remember(helper) { mutableStateOf(channels()) }
    LifecycleResumeEffect(helper) {
        val updated = channels()
        if ((!enabled.first && updated.first) || (!enabled.second && updated.second)) onRestored()
        enabled = updated
        onPauseOrDispose {}
    }
    val blocked = when {
        !enabled.first && digest && !enabled.second -> "Deadline alerts and the daily summary are blocked by Android."
        !enabled.first -> "Deadline alerts are blocked by Android."
        digest && !enabled.second -> "The daily summary is blocked by Android."
        else -> null
    }
    if (blocked != null) {
        Text(blocked, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        KeepBySecondaryButton(onClick = {
            val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
            val intent = if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName) else details
            try {
                context.startActivity(intent)
            } catch (_: android.content.ActivityNotFoundException) {
                context.startActivity(details)
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Open notification settings") }
    } else {
        Text("Deadline alerts are on", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary)
    }
}
