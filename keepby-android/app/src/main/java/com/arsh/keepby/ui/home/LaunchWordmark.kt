package com.arsh.keepby.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.arsh.keepby.ui.theme.KeepByColors
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.arsh.keepby.R
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun rememberWordmarkLaunch(enabled: Boolean, atHome: Boolean): WordmarkLaunch {
    val launch = remember { WordmarkLaunch(enabled) }
    LaunchedEffect(atHome) {
        if (atHome) launch.play() else launch.finish()
    }
    return launch
}

internal class WordmarkLaunch(enabled: Boolean) {
    private var active by mutableStateOf(enabled)
    private var target by mutableStateOf<Rect?>(null)
    private val progress = Animatable(0f)

    val onTitlePositioned: ((Rect) -> Unit)?
        get() = if (active) ({ bounds -> target = bounds }) else null

    suspend fun play() {
        if (!active) return
        try {
            // Never hold up a slow database load or a restored, scrolled list.
            withTimeoutOrNull(450L) { snapshotFlow { target }.filterNotNull().first() } ?: return
            progress.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
        } finally {
            finish()
        }
    }

    fun finish() { active = false }

    @Composable
    fun Overlay() {
        if (active) LaunchWordmark(target) { progress.value }
    }
}

@Composable
internal fun LaunchWordmark(target: Rect?, progress: () -> Float) {
    val light = MaterialTheme.colorScheme.background.luminance() > .5f
    var window by remember { mutableStateOf(Rect.Zero) }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                // Do not activate controls that are still hidden under the launch artwork.
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
            .onGloballyPositioned { window = it.boundsInRoot() }
            .drawBehind { drawRect(Color.Black, alpha = 1f - progress()) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.keepby_splash), contentDescription = null,
            tint = if (light && progress() > .65f) MaterialTheme.colorScheme.onBackground else KeepByColors.OnSurfaceDark,
            modifier = Modifier.requiredSize(288.dp).graphicsLayer {
                if (target != null && !window.isEmpty) {
                    val fraction = progress()
                    val delta = target.center - window.center
                    translationX = delta.x * fraction
                    translationY = delta.y * fraction
                    val scale = 1f + (target.width / 153.dp.toPx() - 1f) * fraction
                    scaleX = scale
                    scaleY = scale
                }
            },
        )
    }
}
