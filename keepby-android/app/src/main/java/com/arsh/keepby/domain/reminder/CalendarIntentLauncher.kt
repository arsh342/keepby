package com.arsh.keepby.domain.reminder

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract

/**
 * Delegates event ticket creation to the user's default calendar app (e.g., Samsung Calendar)
 * via Intent.ACTION_INSERT. Requires zero READ_CALENDAR or WRITE_CALENDAR permissions.
 */
class CalendarIntentLauncher {
    fun launchInsertEvent(
        context: Context,
        title: String,
        startEpochMs: Long,
        description: String? = null,
        location: String? = null,
    ): Boolean {
        // OCR currently extracts dates only. Calendar represents all-day boundaries in UTC.
        val day = DeadlinePolicy.pickerDay(startEpochMs) ?: return false
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, day)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, day + 86_400_000L)
            description?.let { putExtra(CalendarContract.Events.DESCRIPTION, it) }
            location?.let { putExtra(CalendarContract.Events.EVENT_LOCATION, it) }
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
