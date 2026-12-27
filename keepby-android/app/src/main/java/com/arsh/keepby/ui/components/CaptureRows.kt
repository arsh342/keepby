package com.arsh.keepby.ui.components

import com.arsh.keepby.ui.theme.KeepByThemeTokens
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arsh.keepby.core.model.CaptureSummary

// Keep a real record below the slot so it never ends the list above navigation.
private const val RECORDS_BEFORE_BANNER = 3

internal fun LazyListScope.captureRows(
    items: List<CaptureSummary>,
    nowEpochMs: Long,
    selectedId: String?,
    onClick: (String) -> Unit,
    banner: (@Composable () -> Unit)?,
    keyPrefix: String = "",
    sideTabs: Boolean = false,
) {
    fun rows(records: List<CaptureSummary>) {
        items(records, key = { keyPrefix + it.id }) { record ->
            Box(Modifier.animateItem().padding(horizontal = KeepByThemeTokens.pageMargin)) {
                CaptureCard(
                    item = record,
                    inlineCountdown = sideTabs,
                    nowEpochMs = nowEpochMs,
                    selected = record.id == selectedId,
                    onClick = { onClick(record.id) },
                )
            }
        }
    }
    if (banner != null && items.size > RECORDS_BEFORE_BANNER) {
        rows(items.take(RECORDS_BEFORE_BANNER))
        item(key = "inline-banner", contentType = "banner") { banner() }
        rows(items.drop(RECORDS_BEFORE_BANNER))
    } else {
        rows(items)
    }
}
