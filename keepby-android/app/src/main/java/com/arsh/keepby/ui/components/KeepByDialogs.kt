package com.arsh.keepby.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.arsh.keepby.ui.theme.KeepByThemeTokens

private val dialogWidth = Modifier.padding(horizontal = KeepByThemeTokens.pageMargin).fillMaxWidth().testTag("dialogSurface")

@Composable
internal fun KeepByDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    securePolicy: SecureFlagPolicy = SecureFlagPolicy.Inherit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = dialogWidth,
        properties = DialogProperties(usePlatformDefaultWidth = false, securePolicy = securePolicy),
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = containerColor,
        title = title,
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KeepByDateDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    DatePickerDialog(
        onDismissRequest = onDismissRequest,
        modifier = dialogWidth,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        shape = MaterialTheme.shapes.extraLarge,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        content = content,
    )
}
