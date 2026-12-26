package com.arsh.keepby.ui.triage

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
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
 * Policy: ZERO banner ads on this screen to eliminate accidental-tap proximity.
 */
@Composable
fun TriageScreen(
    state: TriageUiState,
    onSwipeAction: (com.arsh.keepby.data.db.CaptureEntity, TriageSwipeDirection) -> Unit,
    onRestoreStreakClick: () -> Unit,
    modifier: Modifier = Modifier,
    sideTabs: Boolean = false,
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
        PageHeading("Cleanup", subtitle = summary.joinToString(" · "), root = true)

        val current = state.queue.firstOrNull()
        if (current == null) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val reclaimed = state.sessionBytesReclaimed.takeIf { it > 0 } ?: state.totalReclaimedBytes
                EmptyStateView(
                    title = "Nothing to clean up",
                    body = if (reclaimed > 0) "You’ve freed ${Formatters.formatBytes(reclaimed)}."
                        else "Items ready for review will appear here.",
                )
                if (state.streakLapsed) {
                    KeepBySecondaryButton(
                        onClick = onRestoreStreakClick,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(KeepByIcons.VideoAd, contentDescription = null)
                        Spacer(modifier = Modifier.padding(start = 6.dp))
                        Text("Watch video & restore streak")
                    }
                }
            }
        } else {
            val supportsWarranty = !com.arsh.keepby.core.model.CaptureCategory.valueOf(current.category).customAlert
            var confirmDelete by remember(current.id) { mutableStateOf(false) }
            if (confirmDelete) {
                AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Delete ${current.title}?") },
                    text = { Text(if (current.mediaPath.isBlank()) "This permanently removes the deadline." else "This permanently removes KeepBy’s copy. The original in your gallery or files stays intact.") },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmDelete = false
                            onSwipeAction(current, TriageSwipeDirection.LEFT_DELETE)
                        }) { Text("Delete") }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDelete = false }) { Text("Keep") }
                    },
                )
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
                        .heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = s.urgent.container, contentColor = s.urgent.content),
                ) {
                    Icon(KeepByIcons.DeleteSweep, contentDescription = null)
                    Text(" Delete", maxLines = 1)
                }
                if (supportsWarranty) KeepBySecondaryButton(
                    onClick = { onSwipeAction(current, TriageSwipeDirection.UP_WARRANTY) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = s.warranty.container, contentColor = s.warranty.content),
                ) {
                    Icon(KeepByIcons.ShieldWarranty, contentDescription = null)
                    Text(" Protect", maxLines = 1)
                }
                KeepByButton(
                    onClick = { onSwipeAction(current, TriageSwipeDirection.RIGHT_SNOOZE) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(KeepByIcons.Snooze, contentDescription = null)
                    Text(" +7d", maxLines = 1)
                }
            }
        }
    }
    }
}
