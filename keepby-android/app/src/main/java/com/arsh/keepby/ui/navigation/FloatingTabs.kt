package com.arsh.keepby.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arsh.keepby.R
import com.arsh.keepby.ui.theme.KeepByColors
import dev.oneuiproject.oneui.R as OneUiR
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private val SideBarWidth = 56.dp

private data class Tab(val label: Int, val icon: Int, val activeIcon: Int)

private val destinations = listOf(
    Tab(R.string.nav_inbox, R.drawable.ic_tab_home_outline, OneUiR.drawable.ic_oui_home),
    Tab(R.string.nav_triage, R.drawable.ic_tab_cleanup_outline, R.drawable.ic_tab_cleanup),
    Tab(R.string.nav_warranty, OneUiR.drawable.ic_oui_lock_outline, OneUiR.drawable.ic_oui_lock),
    Tab(R.string.nav_settings, OneUiR.drawable.ic_oui_settings_outline, OneUiR.drawable.ic_oui_settings),
)

@Composable
internal fun FloatingSearch(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    Surface(
        modifier = modifier.size(SideBarWidth),
        color = if (dark) KeepByColors.NavBarDark else KeepByColors.NavBarLight,
        shape = CircleShape,
        shadowElevation = 6.dp,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(OneUiR.drawable.ic_oui_search),
                contentDescription = stringResource(R.string.cd_search_inbox),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
internal fun FloatingTabs(
    selected: Int,
    vertical: Boolean,
    hazeState: HazeState,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barColor = if (MaterialTheme.colorScheme.background.luminance() < .5f) {
        KeepByColors.NavBarDark
    } else KeepByColors.NavBarLight
    val size = if (vertical) Modifier.width(SideBarWidth).height(200.dp)
        else Modifier.fillMaxWidth().height(56.dp)
    Surface(
        modifier = modifier.then(size),
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 6.dp,
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().selectableGroup().clip(CircleShape)
                .hazeEffect(hazeState) {
                    blurRadius = 12.dp
                    backgroundColor = barColor
                    tints = listOf(HazeTint(barColor.copy(alpha = .9f)))
                    noiseFactor = 0f
                }.padding(4.dp),
        ) {
            val step = (if (vertical) maxHeight else maxWidth) / destinations.size
            val position by animateDpAsState(
                step * selected, tween(250, easing = FastOutSlowInEasing), label = "Active tab",
            )
            Box(
                Modifier.offset {
                    val px = position.roundToPx()
                    if (vertical) androidx.compose.ui.unit.IntOffset(0, px) else androidx.compose.ui.unit.IntOffset(px, 0)
                }.then(if (vertical) Modifier.fillMaxWidth().height(step) else Modifier.width(step).fillMaxHeight())
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .11f), CircleShape),
            )
            val labels = destinations.map { stringResource(it.label) }
            val style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp, fontWeight = FontWeight.Medium)
            val measurer = rememberTextMeasurer()
            // Preserve a single row and the spoken tab names when enlarged text exceeds the pill.
            val density = LocalDensity.current
            val iconOnly = vertical || labels.any { label ->
                val size = measurer.measure(label, style, softWrap = false).size
                with(density) { size.height.toDp() > maxHeight - 24.dp || size.width.toDp() > step - 4.dp }
            }
            val tabs: @Composable () -> Unit = {
                destinations.forEachIndexed { index, tab ->
                    SamsungNavPillItem(
                        selected = index == selected,
                        iconOnly = iconOnly,
                        label = labels[index],
                        iconRes = if (index == selected) tab.activeIcon else tab.icon,
                        onClick = { onSelect(index) },
                        modifier = if (vertical) Modifier.fillMaxWidth().height(step)
                            else Modifier.width(step).fillMaxHeight(),
                    )
                }
            }
            if (vertical) Column { tabs() } else Row { tabs() }
        }
    }
}

@Composable
private fun SamsungNavPillItem(
    selected: Boolean,
    iconOnly: Boolean,
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val emphasis by animateFloatAsState(
        if (selected) 1.07f else .93f, spring(.52f, 480f), label = "Tab emphasis",
    )
    Column(
        modifier = modifier
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab) {
                if (!selected) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = if (iconOnly) label else null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp).graphicsLayer { scaleX = emphasis; scaleY = emphasis },
        )
        if (!iconOnly) Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                letterSpacing = 0.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
