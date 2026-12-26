package com.arsh.keepby.domain.automation

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import java.util.UUID

internal class CalendarExport(private val context: Context) {
    val permissions = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
    fun allowed() = permissions.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    data class Target(val id: Long, val label: String, val key: String)

    fun targets(): List<Target> = buildList {
        if (!allowed()) return@buildList
        val projection = arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE)
        context.contentResolver.query(Calendars.CONTENT_URI, projection,
            "${Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${Calendars.VISIBLE} = 1",
            arrayOf(Calendars.CAL_ACCESS_CONTRIBUTOR.toString()), null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                val account = cursor.getString(2).orEmpty()
                val key = UUID.nameUUIDFromBytes("$id/${cursor.getString(3)}/$account".toByteArray()).toString()
                add(Target(id, listOfNotNull(cursor.getString(1), account).distinct().joinToString(" · "), key))
            }
        }
    }

    fun insert(target: Target, item: CaptureEntity, now: Long): Boolean {
        val values = eventValues(target, item, now) ?: return false
        checkNotNull(context.contentResolver.insert(Events.CONTENT_URI, values))
        return true
    }

    internal fun eventValues(target: Target, item: CaptureEntity, now: Long): ContentValues? {
        val category = CaptureCategory.valueOf(item.category)
        val start = DeadlinePolicy.pickerDay(item.eventStartEpochMs ?: item.expiryEpochMs) ?: return null
        if (category == CaptureCategory.TEMP_CODE || item.calendarExported || start < requireNotNull(DeadlinePolicy.pickerDay(now))) return null
        return ContentValues().apply {
            put(Events.CALENDAR_ID, target.id)
            put(Events.TITLE, "KeepBy · ${category.displayLabel}")
            put(Events.ALL_DAY, 1)
            put(Events.DTSTART, start)
            put(Events.DTEND, start + 86_400_000L)
            put(Events.EVENT_TIMEZONE, "UTC")
            put(Events.AVAILABILITY, Events.AVAILABILITY_FREE)
        }
    }
}
