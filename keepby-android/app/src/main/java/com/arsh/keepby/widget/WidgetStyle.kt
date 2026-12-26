package com.arsh.keepby.widget

import com.arsh.keepby.R
import com.arsh.keepby.ui.components.labelRes
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.*
import com.arsh.keepby.core.model.CaptureCategory
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import com.arsh.keepby.domain.reminder.Agenda
import com.arsh.keepby.ui.theme.KeepByColors
import androidx.compose.ui.graphics.toArgb

internal enum class Topic(val label: String, val provider: Class<out WeekWidget>) {
    WEEK("Next 7 days", WeekWidget::class.java),
    TODAY("Today", TodayWidget::class.java),
    PAYMENTS("Payments", PaymentsWidget::class.java);

    fun component(context: Context) = ComponentName(context, provider)
}

internal enum class Palette(val label: String, val start: Int, val end: Int) {
    BLUE("Blue", KeepByColors.InkBlue.toArgb(), KeepByColors.PrimaryLight.toArgb()),
    NIGHT("Night", 0xff101726.toInt(), 0xff303b54.toInt()),
    LIGHT("Light", 0xffedf3ff.toInt(), 0xffcadfff.toInt());
}

internal val Topic.labelRes get() = when (this) {
    Topic.WEEK -> R.string.week_name
    Topic.TODAY -> R.string.today
    Topic.PAYMENTS -> R.string.payments
}

internal val Palette.labelRes get() = when (this) {
    Palette.BLUE -> R.string.blue
    Palette.NIGHT -> R.string.night
    Palette.LIGHT -> R.string.light
}

internal enum class PanelShape { ROW, COLUMN, CARD }

internal fun panelShape(width: Int, height: Int) = when {
    height <= 100 && height <= width -> PanelShape.ROW
    width <= 110 -> PanelShape.COLUMN
    else -> PanelShape.CARD
}

internal fun panelRadius(width: Int, height: Int): Float {
    val half = minOf(width, height).coerceAtLeast(1) / 2f
    return if (panelShape(width, height) == PanelShape.CARD) minOf(half, 32f) else half
}

internal data class WidgetStyle(
    val topic: Topic,
    val palette: Palette = Palette.BLUE,
    val opacity: Int = 100,
    val blur: Int = 0,
    val calendar: Boolean = topic == Topic.WEEK,
) {
    fun save(context: Context, id: Int) {
        preferences(context, id).edit {
            putString("topic", topic.name)
            putString("palette", palette.name)
            putInt("opacity", opacity)
            putInt("blur", blur)
            putBoolean("calendar", calendar)
        }
    }

    // Render only the panel. RemoteViews cannot sample the launcher's wallpaper.
    fun panel(width: Int, height: Int): Bitmap {
        val w = (width * 2).coerceIn(120, 720)
        val h = (height * 2).coerceIn(60, 360)
        val image = createBitmap(w, h)
        val canvas = Canvas(image)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), palette.start, palette.end, Shader.TileMode.CLAMP)
        val bounds = RectF(0f, 0f, w.toFloat(), h.toFloat())
        // Compensate for the launcher scaling each bitmap axis independently.
        val radius = panelRadius(width, height)
        val rx = radius * w / width.coerceAtLeast(1)
        val ry = radius * h / height.coerceAtLeast(1)
        canvas.drawRoundRect(bounds, rx, ry, paint)
        if (blur > 0) {
            paint.shader = null
            paint.color = Color.argb(35 + blur / 2, 255, 255, 255)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            paint.maskFilter = BlurMaskFilter(8f + blur, BlurMaskFilter.Blur.NORMAL)
            canvas.drawCircle(w * .88f, h * .12f, h * .46f, paint)
            canvas.drawCircle(w * .17f, h * 1.1f, h * .35f, paint)
        }
        return image
    }

    companion object {
        fun preferences(context: Context, id: Int) = context.getSharedPreferences("widget_$id", Context.MODE_PRIVATE)

        fun read(context: Context, id: Int, default: Topic): WidgetStyle {
            val prefs = preferences(context, id)
            val topic = Topic.entries.find { it.name == prefs.getString("topic", null) } ?: default
            return WidgetStyle(topic,
                Palette.entries.find { it.name == prefs.getString("palette", null) } ?: Palette.BLUE,
                prefs.getInt("opacity", 100).coerceIn(0, 100), prefs.getInt("blur", 0).coerceIn(0, 100),
                prefs.getBoolean("calendar", topic == Topic.WEEK))
        }
    }
}

internal fun pinned(context: Context): Map<Int, Topic> = buildMap {
    val manager = AppWidgetManager.getInstance(context)
    Topic.entries.forEach { topic -> manager.getAppWidgetIds(topic.component(context)).forEach { put(it, topic) } }
}

internal data class WidgetContent(
    val label: String,
    val summary: String,
    val counts: List<Int> = emptyList(),
    val metrics: List<String> = emptyList(),
    val entries: List<String> = emptyList(),
    val dueDates: Set<java.time.LocalDate> = emptySet(),
)

internal data class WidgetLayout(
    val add: Boolean, val week: Boolean, val month: Boolean, val columns: Int, val rows: Int, val shortcuts: Int,
    val verticalWeek: Boolean, val verticalStats: Boolean,
)

internal fun widgetLayout(width: Int, height: Int, scale: Float, weekStrip: Boolean): WidgetLayout {
    val w = (width / scale.coerceAtLeast(1f)).toInt()
    val h = (height / scale.coerceAtLeast(1f)).toInt()
    val verticalWeek = weekStrip && w < 260 && h >= 268
    val verticalStats = !weekStrip && h >= 260
    val week = weekStrip && !verticalWeek && w >= 156 && h >= 112
    val month = week && w >= 260 && h >= 408
    val calendarHeight = when {
        verticalWeek -> 196
        verticalStats -> 160
        month -> 220
        week -> 46
        else -> 0
    }
    var space = h - 64 - calendarHeight
    val shortcuts = if (space >= 58 && w >= 108) {
        space -= 58
        when {
            w >= 320 -> 3
            w >= 220 -> 2
            else -> 1
        }
    } else 0
    val columns = if (!verticalStats && space >= 62 && w >= 170) {
        space -= 62
        ((w - 32) / 78).coerceIn(2, 4)
    } else 0
    return WidgetLayout(w >= 234 && h >= 62, week && !month, month, columns, (space / 36).coerceIn(0, if (month || verticalWeek || verticalStats) 2 else 7), shortcuts,
        verticalWeek, verticalStats)
}

internal fun Agenda.content(topic: Topic, locked: Boolean, context: Context? = null): WidgetContent {
    fun text(id: Int, fallback: String) = context?.getString(id) ?: fallback
    fun dueCount(count: Int) = context?.resources?.getQuantityString(R.plurals.due_count, count, count) ?: "$count due"
    if (locked) return WidgetContent("KeepBy", text(R.string.unlock_view, "Unlock to view"))
    val counts = days.map { day ->
        deadlines[day].orEmpty().count {
            when (topic) {
                Topic.TODAY -> day == days.first()
                Topic.PAYMENTS -> it.category.tracksCost
                Topic.WEEK -> true
            }
        }
    }
    val total = counts.sum()
    val summary = when {
        total == 0 -> text(R.string.nothing_due, "Nothing due")
        topic == Topic.PAYMENTS -> context?.resources?.getQuantityString(R.plurals.payment_count, total, total)
            ?: if (total == 1) "1 payment" else "$total payments"
        else -> dueCount(total)
    }
    val window = days.flatMap { deadlines[it].orEmpty() }
    val metrics = when (topic) {
        Topic.PAYMENTS -> listOf("${window.count { it.category == CaptureCategory.BILL }}\n" + text(R.string.bills, "Bills"),
            "${window.count { it.category == CaptureCategory.SUBSCRIPTION }}\n" + text(R.string.renewals, "Renewals"),
            "${counts.first()}\n" + text(R.string.today, "Today"), "${counts[1]}\n" + text(R.string.tomorrow, "Tomorrow"))
        else -> listOf("${counts.first()}\n" + text(R.string.today, "Today"), "${window.size}\n" + text(R.string.this_week, "This week"),
            "${window.count { it.category.tracksCost }}\n" + text(R.string.payments, "Payments"), "$saved\n" + text(R.string.saved, "Saved"))
    }
    val format = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", context?.resources?.configuration?.locales?.get(0) ?: java.util.Locale.getDefault())
    val entries = deadlines.entries.asSequence().sortedBy { it.key }.mapNotNull { (date, items) ->
        val due = if (topic == Topic.PAYMENTS) items.filter { it.category.tracksCost } else items
        if (due.isEmpty()) return@mapNotNull null
        val label = if (due.size == 1) due.first().category.let { text(it.labelRes, it.displayLabel) } else dueCount(due.size)
        val later = if (date > days.last() || (topic == Topic.TODAY && date != days.first())) text(R.string.later, "Later") + " · " else ""
        "$later${date.format(format)}  ·  $label"
    }.take(7).toList()
    return WidgetContent(if (topic == Topic.PAYMENTS) text(R.string.payment_week, "Bills & renewals · 7 days") else text(topic.labelRes, topic.label),
        summary, counts, metrics, entries,
        deadlines.filterValues { items -> items.any { topic != Topic.PAYMENTS || it.category.tracksCost } }.keys,
    )
}
