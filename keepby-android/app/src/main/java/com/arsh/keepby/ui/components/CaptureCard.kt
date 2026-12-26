package com.arsh.keepby.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.stringResource
import com.arsh.keepby.R
import com.arsh.keepby.domain.reminder.RepeatUnit
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.core.util.Formatters

/**
 * Primary reusable list card matching docs/07_DESIGN_LANGUAGE.md Section 7.1.
 * Left: 56dp thumbnail | Center: title, vendor/amount, category tag | Right: 1 countdown pill.
 */
@Composable
fun CaptureCard(
    item: CaptureSummary,
    nowEpochMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    inlineCountdown: Boolean = false,
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surface
    }

    val amountPart = if (item.amountMinor != null && item.currencyCode != null) {
        Formatters.formatMinorCurrency(item.amountMinor, item.currencyCode)
    } else null
    val metaLine = listOfNotNull(item.vendor?.takeIf { it.isNotBlank() && !it.equals(item.title, ignoreCase = true) }, amountPart,
        item.schedule?.let { rule ->
            rule.unit.scheduleLabel(rule.interval)
        })
        .joinToString(" • ")
        .ifBlank { (item.eventStartEpochMs ?: item.expiryEpochMs)?.let { Formatters.formatShortDate(it) } ?: if (item.fileSizeBytes > 0) Formatters.formatBytes(item.fileSizeBytes) else stringResource(R.string.no_deadline) }

    @Composable
    fun Countdown() {
        CountdownPill(item.expiryEpochMs, nowEpochMs, item.category, item.status)
    }

    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        modifier = modifier
            .pressFeedback(source)
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        // One UI flat blocks: tone separation, no border (except wide-pane selection).
        border = if (selected) BorderStroke(1.5.dp, borderColor) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThumbnailImage(
                path = item.thumbnailPath,
                category = item.category,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (inlineCountdown) {
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        CategoryTag(category = item.category)
                        Countdown()
                    }
                } else {
                    CategoryTag(category = item.category)
                }
            }
            if (!inlineCountdown) Countdown()
        }
    }
}

@Composable
internal fun RepeatUnit.unitLabel(single: Boolean) = stringResource(when (this) {
    RepeatUnit.DAY -> if (single) R.string.day_unit else R.string.days_unit
    RepeatUnit.WEEK -> if (single) R.string.week_unit else R.string.weeks_unit
    RepeatUnit.MONTH -> if (single) R.string.month_unit else R.string.months_unit
    RepeatUnit.YEAR -> if (single) R.string.year_unit else R.string.years_unit
})

@Composable
internal fun RepeatUnit.scheduleLabel(interval: Int): String {
    val prefix = stringResource(R.string.every)
    val unit = unitLabel(interval == 1)
    return if (interval == 1) "$prefix $unit" else "$prefix $interval $unit"
}
