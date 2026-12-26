package com.arsh.keepby.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalAccessibilityManager
import kotlinx.coroutines.delay

/** Keep the original record and attachment intact until the undo window expires. */
@Composable
internal fun DeleteConfirmation(title: String, manual: Boolean, onKeep: () -> Unit, onDelete: () -> Unit) {
    var pending by remember { mutableStateOf(false) }
    val commit by rememberUpdatedState(onDelete)
    val timeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        5000L, containsText = true, containsControls = true) ?: 5000L
    if (pending) {
        LaunchedEffect(Unit) {
            delay(timeout)
            if (pending) {
                pending = false
                commit()
            }
        }
    }
    fun keep() {
        pending = false
        onKeep()
    }
    KeepByDialog(
        onDismissRequest = ::keep,
        title = { Text(if (pending) "Deletion scheduled" else "Delete $title?") },
        text = {
            Text(when {
                pending -> "This item will be deleted shortly. Choose Undo to keep it."
                manual -> "This permanently removes the deadline."
                else -> "This removes KeepBy’s copy. The original in your gallery or files stays intact."
            })
        },
        confirmButton = {
            if (pending) KeepByButton(::keep) { Text("Undo") }
            else TextButton(onClick = { pending = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            if (!pending) TextButton(onClick = ::keep) { Text("Keep") }
        },
    )
}
