package com.arsh.keepby.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arsh.keepby.ui.theme.KeepByThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KeepBySlider(
    label: String,
    state: SliderState,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
) {
    val inactive = KeepByThemeTokens.sliderInactive
    val active = if (enabled) MaterialTheme.colorScheme.primary else inactive
    val feedback = LocalHapticFeedback.current
    Slider(
        state = state,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = KeepByThemeTokens.touchTarget)
            .semantics { contentDescription = label },
        onValueChange = { value ->
            if (value != state.value && (value == range.start || value == range.endInclusive)) {
                feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            state.value = value
        },
        thumb = {
            Box(Modifier.size(24.dp).background(MaterialTheme.colorScheme.surface, CircleShape)
                .border(2.dp, active, CircleShape))
        },
        track = {
            Canvas(Modifier.fillMaxWidth().height(18.dp)) {
                val fraction = (state.value - range.start) / (range.endInclusive - range.start)
                val rtl = layoutDirection == LayoutDirection.Rtl
                val start = Offset(if (rtl) size.width else 0f, center.y)
                val end = Offset(size.width - start.x, center.y)
                drawLine(inactive, start, end, size.height, StrokeCap.Round)
                drawLine(active, start, start + (end - start) * fraction, size.height, StrokeCap.Round)
            }
        },
    )
}
