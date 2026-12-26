package com.arsh.keepby.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.*
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import com.arsh.keepby.ui.home.Agenda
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
        canvas.drawRoundRect(bounds, 48f, 48f, paint)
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

internal data class WidgetContent(val label: String, val summary: String, val counts: List<Int> = emptyList())

internal fun Agenda.content(topic: Topic, locked: Boolean): WidgetContent {
    if (locked) return WidgetContent("KeepBy", "Unlock to view")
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
        total == 0 -> "Nothing due"
        topic == Topic.PAYMENTS -> if (total == 1) "1 payment" else "$total payments"
        else -> "$total due"
    }
    return WidgetContent(if (topic == Topic.PAYMENTS) "Bills & renewals · 7 days" else topic.label, summary, counts)
}
