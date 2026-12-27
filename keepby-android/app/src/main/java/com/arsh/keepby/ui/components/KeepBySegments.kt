package com.arsh.keepby.ui.components

import com.arsh.keepby.ui.theme.KeepByThemeTokens
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.rememberTextMeasurer

/** GameVault-style sliding selection. Wrap groups that would truncate labels. */
@Composable
internal fun <T> KeepBySegments(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val feedback = LocalHapticFeedback.current
    BoxWithConstraints(modifier.fillMaxWidth().selectableGroup()) {
        val available = maxWidth
        if (options.isEmpty()) return@BoxWithConstraints
        val style = MaterialTheme.typography.bodyMedium
        val measurer = rememberTextMeasurer()
        val widest = options.maxOf { measurer.measure(it.second, style, softWrap = false).size.width }
        val minimum = with(LocalDensity.current) { widest.toDp() + 16.dp }.coerceAtLeast(KeepByThemeTokens.touchTarget)
        val columns = ((available - 8.dp) / minimum).toInt().coerceIn(1, options.size)
        val rows = (options.size + columns - 1) / columns
        val perRow = (options.size + rows - 1) / rows
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.chunked(perRow).forEach { group ->
                val width = (available - 8.dp) / group.size
                val index = group.indexOfFirst { it.first == selected }
                Box(
                    Modifier.fillMaxWidth().clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface).padding(4.dp),
                ) {
                    if (index >= 0) {
                        val x by animateDpAsState(
                            width * index, tween(250, easing = FastOutSlowInEasing), label = "Selection",
                        )
                        Box(
                            Modifier.matchParentSize(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Box(Modifier.offset { IntOffset(x.roundToPx(), 0) }
                                .width(width).fillMaxHeight()
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .12f), CircleShape))
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        group.forEach { (value, title) ->
                            val source = remember(value) { MutableInteractionSource() }
                            val active = selected == value
                            Box(
                                Modifier.weight(1f).heightIn(min = KeepByThemeTokens.touchTarget)
                                    .pressFeedback(source).clip(CircleShape)
                                    .selectable(active, interactionSource = source, role = Role.RadioButton) {
                                        if (!active) {
                                            feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            onSelect(value)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    title,
                                    style = style,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
