package com.arsh.keepby.ui.triage

import com.arsh.keepby.R
import androidx.compose.ui.res.stringResource
import com.arsh.keepby.ui.components.screenEdges
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import com.arsh.keepby.ui.components.KeepByButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.arsh.keepby.ui.components.KeepBySecondaryButton
import androidx.compose.material3.Text
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.ui.components.EmptyStateView
import com.arsh.keepby.ui.components.PageHeading
import com.arsh.keepby.ui.components.TriageSwipeCard
import com.arsh.keepby.ui.components.TriageSwipeDirection
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens

/**
 * Daily 60s Swipe Triage deck.
 * The swipe deck never hosts ads. Only a completed session can display a stats slot.
 */
@Composable
fun TriageScreen(
    state: TriageUiState,
    onSwipeAction: (com.arsh.keepby.data.db.CaptureEntity, TriageSwipeDirection) -> Unit,
    onRestoreStreakClick: () -> Unit,
    modifier: Modifier = Modifier,
    sideTabs: Boolean = false,
    resultsBanner: (@Composable () -> Unit)? = null,
) {
    val s = KeepByThemeTokens.semantics
    val edges = screenEdges()
    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = edges.calculateTopPadding(), bottom = edges.calculateBottomPadding())
            .padding(horizontal = KeepByThemeTokens.pageMargin, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val remaining = state.queue.size
        val summary = buildList {
            if (remaining > 0) add("$remaining left")
            if (state.currentStreak > 0) add("${state.currentStreak}-day streak")
            if (remaining > 0 && state.sessionBytesReclaimed > 0) add("${Formatters.formatBytes(state.sessionBytesReclaimed)} freed")
        }
        PageHeading(stringResource(R.string.nav_triage), subtitle = summary.joinToString(" · "), root = true)

        val current = state.queue.firstOrNull()
        if (current == null) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.completedSession && state.reviewedCount > 0) {
                    EmptyStateView(
                        title = stringResource(R.string.cleanup_complete),
                        body = buildList {
                            add(stringResource(R.string.cleanup_totals, state.reviewedCount, state.deletedCount))
                            if (state.sessionBytesReclaimed > 0) {
                                add(stringResource(R.string.freed, Formatters.formatBytes(state.sessionBytesReclaimed)))
                            }
                        }.joinToString("\n"),
                    )
                    if (!state.streakLapsed) resultsBanner?.invoke()
                } else {
                    EmptyStateView(
                        title = stringResource(R.string.nothing_cleanup),
                        body = state.totalReclaimedBytes.takeIf { it > 0 }?.let {
                            stringResource(R.string.freed, Formatters.formatBytes(it))
                        },
                    )
                }
                if (state.streakLapsed) {
                    KeepBySecondaryButton(
                        onClick = onRestoreStreakClick,
                        modifier = Modifier.heightIn(min = KeepByThemeTokens.touchTarget),
                    ) {
                        Icon(KeepByIcons.VideoAd, contentDescription = null)
                        Spacer(modifier = Modifier.padding(start = 6.dp))
                        Text(stringResource(R.string.restore_video))
                    }
                }
            }
        } else {
            val supportsWarranty = !com.arsh.keepby.core.model.CaptureCategory.valueOf(current.category).customAlert
            var confirmDelete by remember(current.id) { mutableStateOf(false) }
            if (confirmDelete) {
                com.arsh.keepby.ui.components.DeleteConfirmation(current.title, current.mediaPath.isBlank(),
                    onKeep = { confirmDelete = false },
                    onDelete = {
                        confirmDelete = false
                        onSwipeAction(current, TriageSwipeDirection.LEFT_DELETE)
                    })
            }
            Spacer(modifier = Modifier.height(12.dp))
            state.lastCompletedMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TriageSwipeCard(
                    entity = current,
                    nowEpochMs = state.nowEpochMs,
                    onSwipeCommit = { dir ->
                        if (dir == TriageSwipeDirection.LEFT_DELETE) confirmDelete = true
                        else onSwipeAction(current, dir)
                    },
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (!supportsWarranty) "Swipe left to delete • right to snooze +7d" else "Swipe left to delete • up for warranty • right to snooze +7d",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Accessible non-gesture fallback controls (16dp clearance above bottom edge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = if (sideTabs) 68.dp else 0.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeepBySecondaryButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = KeepByThemeTokens.touchTarget),
                    colors = ButtonDefaults.buttonColors(containerColor = s.danger.container, contentColor = s.danger.content),
                ) {
                    Icon(KeepByIcons.DeleteSweep, contentDescription = null)
                    Text(" " + stringResource(R.string.delete_item), maxLines = 1)
                }
                if (supportsWarranty) KeepBySecondaryButton(
                    onClick = { onSwipeAction(current, TriageSwipeDirection.UP_WARRANTY) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = KeepByThemeTokens.touchTarget),
                    colors = ButtonDefaults.buttonColors(containerColor = s.accent.container, contentColor = s.accent.content),
                ) {
                    Icon(KeepByIcons.ShieldWarranty, contentDescription = null)
                    Text(" " + stringResource(R.string.protect), maxLines = 1)
                }
                KeepByButton(
                    onClick = { onSwipeAction(current, TriageSwipeDirection.RIGHT_SNOOZE) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = KeepByThemeTokens.touchTarget),
                ) {
                    Icon(KeepByIcons.Snooze, contentDescription = null)
                    Text(" +7d", maxLines = 1)
                }
            }
        }
    }
    }
}
