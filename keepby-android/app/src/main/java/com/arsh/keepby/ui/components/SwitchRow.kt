package com.arsh.keepby.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import com.arsh.keepby.ui.theme.KeepByColors
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

@Composable
internal fun SwitchRow(label: String, checked: Boolean, hint: String? = null, change: (Boolean) -> Unit) {
    val feedback = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).toggleable(checked, role = Role.Switch) {
        feedback.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        change(it)
    }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SwitchIndicator(checked)
    }
}

// The row owns the touch target, haptics and accessibility state.
@Composable
private fun SwitchIndicator(checked: Boolean) {
    val width = 40.dp
    val height = 22.dp
    val inset = 2.dp
    val track by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.primary else KeepByThemeTokens.switchOff,
        tween(150), label = "Switch track",
    )
    val travel by animateDpAsState(
        if (checked) width - height else 0.dp,
        tween(150), label = "Switch thumb",
    )
    Box(Modifier.size(width, height).background(track, CircleShape).padding(inset)) {
        Box(Modifier.offset { IntOffset(travel.roundToPx(), 0) }.size(height - inset * 2).background(KeepByColors.SwitchThumb, CircleShape))
    }
}
