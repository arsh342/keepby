package com.arsh.keepby.ui.components

import com.arsh.keepby.ui.theme.KeepByThemeTokens
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

@Composable
internal fun Modifier.pressFeedback(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) .96f else 1f,
        spring(dampingRatio = .68f, stiffness = 650f),
        label = "Touch response",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
internal fun KeepByButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Button(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        },
        modifier = modifier.heightIn(min = KeepByThemeTokens.touchTarget).pressFeedback(source),
        interactionSource = source,
        enabled = enabled,
        colors = colors,
        shape = CircleShape,
        elevation = null,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        content = content,
    )
}

@Composable
internal fun DestructiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = KeepByButton(
    onClick, modifier, enabled,
    colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ),
    content = content,
)

@Composable
internal fun KeepBySecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
    content: @Composable RowScope.() -> Unit,
) = KeepByButton(onClick, modifier, enabled, colors, content)

@Composable
internal fun KeepByField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minLines: Int = 1,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val ink = MaterialTheme.colorScheme.onSurface
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        interactionSource = source,
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = keyboardOptions,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink, fontFeatureSettings = "tnum"),
        cursorBrush = SolidColor(ink),
        decorationBox = { input ->
            Column {
                CompositionLocalProvider(LocalContentColor provides ink.copy(alpha = .78f)) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, label)
                }
                Box(
                    Modifier.fillMaxWidth().heightIn(min = KeepByThemeTokens.touchTarget)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { input() }
                HorizontalDivider(
                    thickness = if (focused) 2.dp else 1.dp,
                    color = if (focused) ink else ink.copy(alpha = .48f),
                )
            }
        },
    )
}

@Composable
internal fun keepByFieldColors(): TextFieldColors {
    val ink = MaterialTheme.colorScheme.onSurface
    return TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        cursorColor = ink,
        focusedIndicatorColor = ink,
        unfocusedIndicatorColor = ink.copy(alpha = .48f),
        focusedLabelColor = ink,
        unfocusedLabelColor = ink.copy(alpha = .78f),
    )
}

@Composable
internal fun ImportOption(
    title: String,
    detail: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        },
        modifier = Modifier.fillMaxWidth().pressFeedback(source),
        shape = MaterialTheme.shapes.large,
        interactionSource = source,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val tone = KeepByThemeTokens.semantics.neutral
            Surface(color = tone.container, shape = CircleShape) {
                Icon(icon, null, Modifier.padding(11.dp).size(24.dp), tint = tone.content)
            }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
