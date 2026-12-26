package com.arsh.keepby.ui.components

import com.arsh.keepby.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.asPaddingValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureStatus
import com.arsh.keepby.core.model.RewardPlacement
import com.arsh.keepby.core.model.UrgencyLevel
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import com.arsh.keepby.ui.theme.SemanticPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun categorySemanticPair(category: CaptureCategory): SemanticPair {
    val s = KeepByThemeTokens.semantics
    return when (category) {
        CaptureCategory.RETURN_REFUND -> s.safe
        CaptureCategory.WARRANTY -> s.warranty
        CaptureCategory.EVENT_TICKET -> s.event
        CaptureCategory.BILL -> s.soon
        CaptureCategory.SUBSCRIPTION -> s.warranty
        CaptureCategory.COUPON -> s.safe
        CaptureCategory.REMINDER -> s.event
        CaptureCategory.TEMP_CODE -> s.tempCode
    }
}

fun categoryIcon(category: CaptureCategory): ImageVector = when (category) {
    CaptureCategory.RETURN_REFUND -> KeepByIcons.Inbox
    CaptureCategory.WARRANTY -> KeepByIcons.ShieldWarranty
    CaptureCategory.EVENT_TICKET -> KeepByIcons.Ticket
    CaptureCategory.BILL -> KeepByIcons.PdfFile
    CaptureCategory.SUBSCRIPTION -> KeepByIcons.Refresh
    CaptureCategory.COUPON -> KeepByIcons.TagCode
    CaptureCategory.REMINDER -> KeepByIcons.Snooze
    CaptureCategory.TEMP_CODE -> KeepByIcons.TagCode
}

@Composable
fun CategoryTag(category: CaptureCategory, modifier: Modifier = Modifier) {
    val colors = categorySemanticPair(category)
    Surface(
        modifier = modifier,
        color = colors.container,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = stringResource(category.labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = colors.content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun CountdownPill(
    expiryEpochMs: Long?,
    nowEpochMs: Long,
    category: CaptureCategory,
    status: CaptureStatus,
    modifier: Modifier = Modifier,
) {
    val s = KeepByThemeTokens.semantics
    val urgency = Formatters.urgencyLevel(expiryEpochMs, nowEpochMs, category, status)
    val label = Formatters.formatCountdown(expiryEpochMs, nowEpochMs, category, status,
        resources = androidx.compose.ui.platform.LocalResources.current)
    val pair = when (urgency) {
        UrgencyLevel.EXPIRED, UrgencyLevel.URGENT -> s.urgent
        UrgencyLevel.SOON -> s.soon
        UrgencyLevel.PROTECTED -> s.warranty
        UrgencyLevel.SAFE -> s.safe
    }
    Surface(
        modifier = modifier,
        color = pair.container,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = pair.content,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
fun ThumbnailImage(
    path: String?,
    category: CaptureCategory,
    modifier: Modifier = Modifier,
    maxSidePx: Int = 320,
) {
    var bitmap by remember(path, maxSidePx) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path, maxSidePx) {
        bitmap = if (!path.isNullOrBlank()) {
            withContext(Dispatchers.IO) { decodeSampledBitmap(path, maxSidePx) }
        } else {
            null
        }
    }
    val colors = categorySemanticPair(category)
    Box(
        modifier = modifier.background(colors.container),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = null,
                tint = colors.content,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private fun decodeSampledBitmap(path: String, maxSidePx: Int): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > maxSidePx || bounds.outHeight / sample > maxSidePx) sample *= 2
    return runCatching {
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()
}

enum class TriageSwipeDirection { LEFT_DELETE, RIGHT_SNOOZE, UP_WARRANTY }

/**
 * Interactive swipe deck card matching docs/07_DESIGN_LANGUAGE.md Section 7.2.
 * Thresholds: >30% width horizontal (Delete / Snooze +7d), >20% height upward (Protect Warranty).
 */
@Composable
fun TriageSwipeCard(
    entity: CaptureEntity,
    nowEpochMs: Long,
    onSwipeCommit: (TriageSwipeDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val offset = remember(entity.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var cardSize by remember { mutableStateOf(IntSize(1, 1)) }
    var crossedThreshold by remember(entity.id) { mutableStateOf(false) }

    val category = remember(entity.category) {
        runCatching { CaptureCategory.valueOf(entity.category) }.getOrDefault(CaptureCategory.RETURN_REFUND)
    }
    val status = remember(entity.status) {
        runCatching { CaptureStatus.valueOf(entity.status) }.getOrDefault(CaptureStatus.ACTIVE)
    }

    val semantics = KeepByThemeTokens.semantics
    val xThreshold = cardSize.width * 0.30f
    val yThreshold = cardSize.height * 0.20f

    val activeDir = when {
        offset.value.x < -xThreshold -> TriageSwipeDirection.LEFT_DELETE
        offset.value.x > xThreshold -> TriageSwipeDirection.RIGHT_SNOOZE
        !category.customAlert && offset.value.y < -yThreshold && abs(offset.value.x) < xThreshold -> TriageSwipeDirection.UP_WARRANTY
        else -> null
    }

    val overlayPair = when (activeDir) {
        TriageSwipeDirection.LEFT_DELETE -> semantics.urgent
        TriageSwipeDirection.RIGHT_SNOOZE -> semantics.safe
        TriageSwipeDirection.UP_WARRANTY -> semantics.warranty
        null -> null
    }
    val overlayLabel = when (activeDir) {
        TriageSwipeDirection.LEFT_DELETE -> if (entity.fileSizeBytes == 0L) stringResource(R.string.delete_item) else "Delete & free ${Formatters.formatBytes(entity.fileSizeBytes)}"
        TriageSwipeDirection.RIGHT_SNOOZE -> "Snooze +7d"
        TriageSwipeDirection.UP_WARRANTY -> "Protect Warranty"
        null -> null
    }

    Surface(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .onSizeChanged { cardSize = it }
            .offset { IntOffset(offset.value.x.roundToInt(), offset.value.y.roundToInt()) }
            .graphicsLayer {
                rotationZ = (offset.value.x / cardSize.width.coerceAtLeast(1)) * 9f
            }
            .shadow(elevation = if (activeDir != null) 8.dp else 2.dp, shape = MaterialTheme.shapes.extraLarge)
            .pointerInput(entity.id, cardSize) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            val next = Offset(offset.value.x + dragAmount.x, offset.value.y + dragAmount.y)
                            offset.snapTo(next)
                            val nowCrossed = abs(next.x) > xThreshold || (!category.customAlert && next.y < -yThreshold)
                            if (nowCrossed && !crossedThreshold) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            crossedThreshold = nowCrossed
                        }
                    },
                    onDragEnd = {
                        val current = offset.value
                        val direction = when {
                            current.x < -xThreshold -> TriageSwipeDirection.LEFT_DELETE
                            current.x > xThreshold -> TriageSwipeDirection.RIGHT_SNOOZE
                            !category.customAlert && current.y < -yThreshold -> TriageSwipeDirection.UP_WARRANTY
                            else -> null
                        }
                        if (direction != null) {
                            if (direction == TriageSwipeDirection.LEFT_DELETE) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            scope.launch { offset.snapTo(Offset.Zero) }
                            onSwipeCommit(direction)
                        } else {
                            scope.launch {
                                offset.animateTo(
                                    Offset.Zero,
                                    animationSpec = spring(
                                        dampingRatio = 0.8f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                        crossedThreshold = false
                    },
                    onDragCancel = {
                        scope.launch {
                            offset.animateTo(
                                Offset.Zero,
                                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                            )
                        }
                        crossedThreshold = false
                    },
                )
            },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = overlayPair?.let { BorderStroke(1.dp, it.content) },
    ) {
        Box {
            Column {
                ThumbnailImage(
                    path = entity.mediaPath.takeIf { entity.mimeType.startsWith("image/") } ?: entity.thumbnailPath,
                    category = category,
                    maxSidePx = 1080,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .height(300.dp)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
                )
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryTag(category = category)
                        CountdownPill(
                            expiryEpochMs = entity.expiryEpochMs,
                            nowEpochMs = nowEpochMs,
                            category = category,
                            status = status,
                        )
                    }
                    Text(
                        text = entity.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        entity.vendor?.takeIf { it.isNotBlank() }?.let(::add)
                        if (entity.amountMinor != null && entity.currencyCode != null) {
                            add(Formatters.formatMinorCurrency(entity.amountMinor, entity.currencyCode))
                        }
                        if (entity.fileSizeBytes > 0) add(Formatters.formatBytes(entity.fileSizeBytes))
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (overlayPair != null && overlayLabel != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(overlayPair.container.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = overlayLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        color = overlayPair.content,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }
    }
}

data class ActionChipItem(
    val label: String,
    val icon: ImageVector,
    val showRewardedIcon: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun ActionChipRow(
    actions: List<ActionChipItem>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.take(3).forEach { action ->
            val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val feedback = LocalHapticFeedback.current
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = KeepByThemeTokens.touchTarget)
                    .clip(RoundedCornerShape(999.dp))
                    .pressFeedback(source)
                    .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current) {
                        feedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        action.onClick()
                    },
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,

            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (action.showRewardedIcon) {
                        Icon(
                            imageVector = KeepByIcons.VideoAd,
                            contentDescription = "Rewarded video",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun EmptyStateView(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    primaryLabel: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
) {
    val compact = WindowInsets.isImeVisible
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = if (compact) 8.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (!body.isNullOrBlank()) {
            Text(body, Modifier.widthIn(max = 380.dp), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        if (primaryLabel != null && onPrimaryClick != null) {
            androidx.compose.material3.TextButton(onClick = onPrimaryClick, modifier = Modifier.heightIn(min = KeepByThemeTokens.touchTarget)) {
                Text(primaryLabel, color = KeepByThemeTokens.link)
            }
        }
    }
}

@Composable
fun OcrLoadingOverlay(
    statusLabel: String,
    current: Int,
    total: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        LinearProgressIndicator(
            progress = { if (total > 0) current.toFloat() / total.toFloat() else 0f },
            modifier = Modifier.fillMaxWidth(0.75f),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerLow,
        )
        Text(
            text = "$current / $total processed locally",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun RewardedUnlockDialog(
    placement: RewardPlacement,
    adReady: Boolean,
    onWatchVideo: () -> Unit,
    onDismiss: () -> Unit,
) {
    KeepByDialog(
        onDismissRequest = onDismiss,
        title = { Text(placement.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(placement.description, style = MaterialTheme.typography.bodyLarge)
                if (!adReady) {
                    Text(
                        text = "No video available. Try again shortly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            KeepByButton(onClick = onWatchVideo, enabled = adReady) {
                Text(stringResource(R.string.watch_video))
            }
        },
        dismissButton = {
            KeepBySecondaryButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

// Use these as scroll content padding, never as padding around a list viewport.
@Composable
internal fun screenEdges() =
    WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun SystemBarFades(modifier: Modifier = Modifier) {
    val edges = screenEdges()
    val bg = MaterialTheme.colorScheme.background
    val clear = bg.copy(alpha = 0f)
    val rim = bg.copy(alpha = .88f)
    val mid = bg.copy(alpha = .62f)
    Box(modifier) {
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .height(edges.calculateTopPadding() + 6.dp)
                .background(Brush.verticalGradient(0f to rim, .55f to mid, 1f to clear)),
        )
        if (!WindowInsets.isImeVisible) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .height(edges.calculateBottomPadding() + 6.dp)
                    .background(Brush.verticalGradient(0f to clear, .45f to mid, 1f to rim)),
            )
        }
    }
}
