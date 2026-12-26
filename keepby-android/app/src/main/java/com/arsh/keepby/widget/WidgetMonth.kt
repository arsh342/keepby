package com.arsh.keepby.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.arsh.keepby.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields

private val cells = intArrayOf(R.id.month_0, R.id.month_1, R.id.month_2, R.id.month_3,
    R.id.month_4, R.id.month_5, R.id.month_6)

internal fun RemoteViews.bindMonth(
    context: Context, today: LocalDate, ink: Int, dueDates: Set<LocalDate>, visible: Boolean,
) {
    removeAllViews(R.id.widget_grid)
    setViewVisibility(R.id.widget_month_title, if (visible) View.VISIBLE else View.GONE)
    setViewVisibility(R.id.widget_grid, if (visible) View.VISIBLE else View.GONE)
    setTextViewText(R.id.widget_month_title, "")
    if (!visible) return

    val locale = context.resources.configuration.locales[0]
    val first = today.withDayOfMonth(1)
    val offset = (first.dayOfWeek.value - WeekFields.of(locale).firstDayOfWeek.value + 7) % 7
    val weeks = (first.lengthOfMonth() + offset + 6) / 7
    val weekday = DateTimeFormatter.ofPattern("EEEEE", locale)
    setTextViewText(R.id.widget_month_title, today.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)))
    setTextColor(R.id.widget_month_title, ink)
    for (row in -1 until weeks) {
        val line = RemoteViews(context.packageName, R.layout.widget_month_row)
        cells.forEachIndexed { column, id ->
            val date = first.plusDays((row * 7 + column - offset).toLong())
            val label = when {
                row == -1 -> date.format(weekday)
                date.month != today.month -> ""
                date in dueDates -> "${date.dayOfMonth} •"
                else -> date.dayOfMonth.toString()
            }
            line.setTextViewText(id, label)
            line.setTextColor(id, ink)
            line.setInt(id, "setBackgroundResource", if (date == today) R.drawable.widget_today else 0)
        }
        addView(R.id.widget_grid, line)
    }
}
