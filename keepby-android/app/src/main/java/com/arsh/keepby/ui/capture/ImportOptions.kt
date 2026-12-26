package com.arsh.keepby.ui.capture

import com.arsh.keepby.core.model.CaptureDraft
import java.time.Instant
import java.time.ZoneId

internal fun CaptureDraft.applyOptions(options: DeadlineOptions, zone: ZoneId = ZoneId.systemDefault()): CaptureDraft {
    val date = Instant.ofEpochMilli(requireNotNull(parsed.expiryEpochMs)).atZone(zone).toLocalDate()
    return copy(
        leadDays = options.lead,
        schedule = if (parsed.category.canRepeat) options.schedule(date) else null,
        parsed = if (parsed.category.tracksCost) parsed.copy(
            amountMinor = options.minor,
            currencyCode = options.currency.takeIf { options.minor != null },
        ) else parsed,
    )
}
