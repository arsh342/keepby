package com.arsh.keepby.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.arsh.keepby.ui.theme.KeepByThemeTokens

@Composable
internal fun KeepByDialog(
    onDismissRequest: () -> Unit,
    title: (@Composable () -> Unit)?,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    securePolicy: SecureFlagPolicy = SecureFlagPolicy.Inherit,
) {
    BottomDialogWindow(onDismissRequest, securePolicy) {
        val ink = MaterialTheme.colorScheme.onSurface
        val body = MaterialTheme.typography.bodyLarge
        Surface(
            modifier = Modifier.padding(KeepByThemeTokens.pageMargin)
                .widthIn(max = 600.dp).fillMaxWidth().testTag("dialogSurface"),
            shape = MaterialTheme.shapes.large,
            color = KeepByThemeTokens.dialogSurface,
            contentColor = ink,
        ) {
            Column(Modifier.padding(bottom = 12.dp)) {
                // Keep actions reachable above the IME even with large type or a short window.
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (title != null) {
                        Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)
                            .semantics { heading() }) {
                            ProvideTextStyle(body.copy(fontWeight = FontWeight.SemiBold), title)
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = if (title == null) 0.dp else 24.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides ink.copy(alpha = .9f)) {
                            ProvideTextStyle(body, text)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (dismissButton != null) {
                        Box(Modifier.weight(1f)) { dismissButton() }
                        VerticalDivider(Modifier.height(16.dp), color = ink.copy(alpha = .16f))
                    }
                    Box(Modifier.weight(1f)) { confirmButton() }
                }
            }
        }
    }
}

// Position the surface during layout. Changing window gravity after show can expose a centered frame.
@Composable
private fun BottomDialogWindow(
    onDismissRequest: () -> Unit,
    securePolicy: SecureFlagPolicy,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            securePolicy = securePolicy,
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            // Outside taps now land inside the full-screen window, behind the Material surface.
            Spacer(Modifier.matchParentSize().pointerInput(onDismissRequest) {
                detectTapGestures { onDismissRequest() }
            })
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.BottomCenter) {
                content()
            }
        }
    }
}

@Composable
internal fun DialogAction(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val emphasis = MaterialTheme.typography.bodyLarge.copy(
        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
    )
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = KeepByThemeTokens.touchTarget),
        colors = ButtonDefaults.textButtonColors(contentColor = ink, disabledContentColor = ink.copy(alpha = .38f)),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
    ) {
        ProvideTextStyle(emphasis) { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KeepByDateDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    state: DatePickerState,
) = KeepByDialog(
    onDismissRequest = onDismissRequest,
    title = null,
    text = {
        DatePicker(
            state = state,
            colors = DatePickerDefaults.colors(containerColor = KeepByThemeTokens.dialogSurface),
        )
    },
    confirmButton = confirmButton,
    dismissButton = dismissButton,
)
