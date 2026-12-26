package com.arsh.keepby.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.arsh.keepby.R
import com.arsh.keepby.domain.reminder.NotificationHelper
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

internal fun compactWidget(
    context: Context, content: WidgetContent, style: WidgetStyle, width: Int, height: Int,
    today: LocalDate, ink: Int, intent: Intent, shape: PanelShape,
): RemoteViews {
    val column = shape == PanelShape.COLUMN
    val metrics = context.resources.displayMetrics
    val scale = context.resources.configuration.fontScale.coerceAtLeast(1f)
    val length = (if (column) height else width) / scale
    val unlocked = content.counts.size == 7
    val add = unlocked && minOf(width, height) >= 56 && length >= (if (column) 148 else 176)
    // Align the circle's center with the center of the capsule's end cap.
    val cross = if (column) width else height
    val end = if (add) (cross - 48) / 2f else 6f
    val available = length - (if (add) 48 + end else 6f) / scale
    val showWeek = unlocked && style.calendar && available >= (if (column) 244 else 296)
    val metricsOnly = unlocked && !style.calendar && content.metrics.isNotEmpty() && available >= 244
    val narrow = available < 155 || column
    val tiny = height / scale < 48 || (column && length < 98)
    val layout = if (column) R.layout.widget_column else R.layout.widget_row
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    val inset = (metrics.density * 4).roundToInt()
    val edge = (metrics.density * end).roundToInt()
    val label = when (style.topic) {
        Topic.WEEK -> R.string.week_short
        Topic.TODAY -> R.string.today
        Topic.PAYMENTS -> if (column && width / scale < 74) R.string.bills else R.string.payments
    }
    return RemoteViews(context.packageName, layout).apply {
        setImageViewBitmap(R.id.week_background, style.panel(width, height))
        setInt(R.id.week_background, "setImageAlpha", style.opacity * 255 / 100)
        setViewPadding(R.id.widget_body, inset, inset, if (column) inset else edge, if (column) edge else inset)
        setContentDescription(R.id.compact_title, "${content.label}, ${content.summary}")
        setTextColor(R.id.week_label, ink)
        setTextColor(R.id.week_summary, ink)
        setViewVisibility(R.id.week_label, if (tiny || !unlocked) View.GONE else View.VISIBLE)
        setTextViewText(R.id.week_label, if (narrow || showWeek || metricsOnly || available < 204) context.getString(label) else content.label)
        setTextViewText(R.id.week_summary, when {
            !unlocked -> if (narrow) "KeepBy" else content.summary
            narrow || showWeek || metricsOnly -> content.counts.sum().toString()
            else -> content.summary
        })
        setTextViewTextSize(R.id.week_summary, TypedValue.COMPLEX_UNIT_SP, if (narrow && unlocked) 20f else 16f)
        removeAllViews(R.id.week_days)
        setViewVisibility(R.id.week_days, if (showWeek || metricsOnly) View.VISIBLE else View.GONE)
        val dayLayout = if (column) R.layout.widget_column_day else R.layout.widget_row_day
        fun cell(text: String, description: String, highlight: Boolean = false) {
            addView(R.id.week_days, RemoteViews(context.packageName, dayLayout).apply {
                setTextViewText(R.id.compact_day, text)
                setTextColor(R.id.compact_day, ink)
                setContentDescription(R.id.compact_day, description)
                setInt(R.id.compact_day, "setBackgroundResource", if (highlight) R.drawable.widget_today else 0)
            })
        }
        if (showWeek) {
            val locale = context.resources.configuration.locales[0]
            val pattern = when {
                !column -> "EEEEE\nd"
                width / scale >= 94 -> "EEE  d"
                width / scale >= 52 -> "EEEEE  d"
                else -> "d"
            }
            val format = DateTimeFormatter.ofPattern(pattern, locale)
            content.counts.forEachIndexed { i, count ->
                val date = today.plusDays(i.toLong())
                val due = context.resources.getQuantityString(R.plurals.due_count, count, count)
                cell(date.format(format) + if (count > 0) "•" else "", "$date, $due", i == 0)
            }
        } else if (metricsOnly) {
            content.metrics.take(if (column) 4 else (available / 115).toInt()).forEach {
                cell(if (column) it.replace('\n', ' ') else it, it)
            }
        }
        if (add) {
            val icon = createBitmap(72, 72)
            val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
            }
            Canvas(icon).apply {
                drawLine(12f, 36f, 60f, 36f, pen)
                drawLine(36f, 12f, 36f, 60f, pen)
            }
            setImageViewBitmap(R.id.week_add, icon)
        }
        setViewVisibility(R.id.week_add, if (add) View.VISIBLE else View.GONE)
        val target = Intent(intent).setAction("com.arsh.keepby.widget.add")
            .putExtra(NotificationHelper.EXTRA_OPEN_ROUTE, NotificationHelper.ROUTE_ADD)
        setOnClickPendingIntent(R.id.week_add, PendingIntent.getActivity(context, R.id.week_add, target, flags))
        setOnClickPendingIntent(R.id.week_root, PendingIntent.getActivity(context, 0, intent, flags))
    }
}
