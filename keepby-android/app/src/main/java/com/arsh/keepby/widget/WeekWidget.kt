package com.arsh.keepby.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.MainActivity
import com.arsh.keepby.R
import com.arsh.keepby.domain.reminder.NotificationHelper
import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.domain.reminder.agendaFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class TodayWidget : WeekWidget()
class PaymentsWidget : WeekWidget()

open class WeekWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as KeepByApp
        observeIfPinned(app)
        val pending = goAsync()
        scope.launch {
            try { update(app) } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        onUpdate(context, manager, intArrayOf(id))
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { context.deleteSharedPreferences("widget_$it") }
    }

    override fun onDisabled(context: Context) {
        if (pinned(context).isEmpty()) {
            observer?.cancel()
            observer = null
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var observer: Job? = null
        private val dayIds = listOf(R.id.day_0, R.id.day_1, R.id.day_2, R.id.day_3, R.id.day_4, R.id.day_5, R.id.day_6)

        fun observeIfPinned(app: KeepByApp) {
            if (observer?.isActive == true || pinned(app).isEmpty()) return
            observer = scope.launch {
                val container = app.container
                combine(container.repository.observeActiveSummaries(),
                    container.prefsStore.settingsFlow.map { it.appLockEnabled }.distinctUntilChanged()
                ) { records, _ -> records }.collect { update(app, it) }
            }
        }

        internal suspend fun update(app: KeepByApp, records: List<CaptureSummary>? = null) {
            val container = app.container
            val items = records ?: container.repository.observeActiveSummaries().first()
            val agenda = agendaFor(items, container.clock.nowEpochMs())
            val manager = AppWidgetManager.getInstance(app)
            pinned(app).forEach { (id, default) ->
                val options = manager.getAppWidgetOptions(id)
                val portrait = app.resources.configuration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
                val width = options.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
                    else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 280)
                val height = options.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
                    else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
                val style = WidgetStyle.read(app, id, default)
                container.prefsStore.withLockSetting { locked ->
                    val content = agenda.content(style.topic, locked, app)
                    fun render(w: Int, h: Int) = views(app, content, style, w, h, agenda.days.first())
                    // Supply launcher-specific layouts for rotation and fold state changes.
                    @Suppress("DEPRECATION")
                    val sizes = if (android.os.Build.VERSION.SDK_INT >= 31)
                        options.getParcelableArrayList<android.util.SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                            ?.distinct()?.filter { it.width > 0 && it.height > 0 }.orEmpty()
                    else emptyList()
                    val panel = if (android.os.Build.VERSION.SDK_INT >= 31 && sizes.size in 1..4) {
                        RemoteViews(sizes.associateWith { render(it.width.toInt(), it.height.toInt()) })
                    } else render(width, height)
                    manager.updateAppWidget(id, panel)
                }
            }
        }

        internal fun views(
            context: Context, content: WidgetContent, style: WidgetStyle, width: Int, height: Int,
            today: LocalDate = LocalDate.now(),
        ): RemoteViews {
            val intent = Intent(context, MainActivity::class.java)
                .setAction("com.arsh.keepby.WEEK")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(NotificationHelper.EXTRA_OPEN_ROUTE, NotificationHelper.ROUTE_HOME)
            val ink = if (style.palette == Palette.LIGHT) Color.rgb(16, 39, 87) else Color.WHITE
            val scale = context.resources.configuration.fontScale
            val layout = widgetLayout(width, height, scale, style.calendar)
            val unlocked = content.counts.size == 7
            val shape = panelShape(width, height)
            if (shape != PanelShape.CARD) {
                return compactWidget(context, content, style, width, height, today, ink, intent, shape)
            }
            val showDays = unlocked && layout.week
            val list = unlocked && (layout.verticalWeek || layout.verticalStats)
            val small = width < 218 * scale
            val formatter = DateTimeFormatter.ofPattern(if (width >= 360 * scale) "EEE\nd" else "EEEEE\nd", context.resources.configuration.locales[0])
            return RemoteViews(context.packageName, R.layout.week_widget).apply {
                val density = context.resources.displayMetrics.density
                val inset = ((if (small) 10 else 16) * density).toInt()
                val vertical = if ((layout.month && unlocked) || list) inset else 0
                setViewPadding(R.id.widget_body, inset, vertical, inset, vertical)
                bindMonth(context, today, ink, content.dueDates, unlocked && layout.month)
                if (list) {
                    val dayFormat = DateTimeFormatter.ofPattern(if (small) "EEE d" else "EEE d MMM",
                        context.resources.configuration.locales[0])
                    val lines = if (layout.verticalWeek) content.counts.mapIndexed { i, count ->
                        val day = today.plusDays(i.toLong()).format(dayFormat)
                        val due = context.resources.getQuantityString(R.plurals.due_count, count, count)
                        "$day   ·   " + if (small) count.toString() else due
                    } else content.metrics.map { it.replace('\n', ' ') }
                    setViewVisibility(R.id.widget_grid, View.VISIBLE)
                    lines.forEachIndexed { i, text ->
                        val row = if (layout.verticalWeek) R.layout.widget_column_day else R.layout.widget_stat_row
                        addView(R.id.widget_grid, RemoteViews(context.packageName, row).apply {
                            setTextViewText(R.id.compact_day, text)
                            setTextColor(R.id.compact_day, ink)
                            if (layout.verticalWeek && i == 0) {
                                setInt(R.id.compact_day, "setBackgroundResource", R.drawable.widget_today)
                            }
                        })
                    }
                }
                setImageViewBitmap(R.id.week_background, style.panel(width, height))
                setInt(R.id.week_background, "setImageAlpha", style.opacity * 255 / 100)
                setTextViewText(R.id.week_label, if (width < 220 && style.topic == Topic.PAYMENTS && content.counts.isNotEmpty()) context.getString(R.string.payments) else content.label)
                setTextViewText(R.id.week_summary, content.summary)
                setTextColor(R.id.week_label, ink)
                setTextColor(R.id.week_summary, ink)
                setTextViewTextSize(R.id.week_summary, android.util.TypedValue.COMPLEX_UNIT_SP,
                    if (small || height < 65) 16f else 22f)
                // Distribute spare height around the week strip before centering the stack.
                val extra = if (showDays) {
                    val occupied = 112 + (if (layout.shortcuts > 0) 58 else 0) +
                        (if (layout.columns > 0) 62 else 0) + minOf(content.entries.size, layout.rows) * 36
                    ((height / scale.coerceAtLeast(1f) - occupied) / 2).coerceIn(0f, 36f)
                } else 0f
                val gap = (extra * density).toInt()
                setViewPadding(R.id.week_days, 0, gap, 0, gap)
                setViewVisibility(R.id.week_days, if (showDays) View.VISIBLE else View.GONE)
                dayIds.forEachIndexed { i, dayId ->
                    val day = today.plusDays(i.toLong())
                    val count = content.counts.getOrNull(i) ?: 0
                    val label = day.format(formatter) + if (count > 0) "•" else ""
                    setTextViewTextSize(dayId, android.util.TypedValue.COMPLEX_UNIT_SP, if (small) 11f else 13f)
                    setTextViewText(dayId, if (showDays) label else "")
                    setContentDescription(dayId, if (showDays) "$day, " + context.resources.getQuantityString(R.plurals.due_count, count, count) else null)
                    setTextColor(dayId, ink)
                    setInt(dayId, "setBackgroundResource", if (i == 0) R.drawable.widget_today else 0)
                }
                fun shortcut(view: Int, route: String, visible: Boolean) {
                    setViewVisibility(view, if (visible && unlocked) View.VISIBLE else View.GONE)
                    if (view != R.id.widget_grid) setTextColor(view, ink)
                    val target = Intent(intent).setAction("com.arsh.keepby.widget.$route")
                        .putExtra(NotificationHelper.EXTRA_OPEN_ROUTE, route)
                    setOnClickPendingIntent(view, PendingIntent.getActivity(context, view, target,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                }
                shortcut(R.id.week_add, NotificationHelper.ROUTE_ADD, layout.add)
                if (unlocked && (layout.month || list)) shortcut(R.id.widget_grid, NotificationHelper.ROUTE_CALENDAR, true)
                shortcut(R.id.widget_calendar, NotificationHelper.ROUTE_CALENDAR, layout.shortcuts > 0)
                shortcut(R.id.widget_vault, NotificationHelper.ROUTE_VAULT, layout.shortcuts >= 2)
                shortcut(R.id.widget_insights, NotificationHelper.ROUTE_INSIGHTS, layout.shortcuts == 3)
                setViewVisibility(R.id.widget_actions, if (unlocked && layout.shortcuts > 0) View.VISIBLE else View.GONE)
                removeAllViews(R.id.widget_stats)
                removeAllViews(R.id.widget_upcoming)
                val metrics = content.metrics.take(layout.columns)
                setViewVisibility(R.id.widget_stats, if (unlocked && metrics.isNotEmpty()) View.VISIBLE else View.GONE)
                if (unlocked) {
                    metrics.forEach { metric ->
                        addView(R.id.widget_stats, RemoteViews(context.packageName, R.layout.widget_metric).apply {
                            setTextViewText(R.id.widget_metric, metric)
                            setTextColor(R.id.widget_metric, ink)
                        })
                    }
                    content.entries.take(layout.rows).forEach { line ->
                        addView(R.id.widget_upcoming, RemoteViews(context.packageName, R.layout.widget_entry).apply {
                            setTextViewText(R.id.widget_entry, line)
                            setTextColor(R.id.widget_entry, ink)
                        })
                    }
                }
                setOnClickPendingIntent(R.id.week_root, PendingIntent.getActivity(context, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
}
