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
import com.arsh.keepby.ui.home.agendaFor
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
                    manager.updateAppWidget(id, views(app, agenda.content(style.topic, locked),
                        style, width, height, agenda.days.first()))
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
            val showDays = style.calendar && content.counts.size == 7 && width >= 218 * scale && height >= 112 * scale
            val formatter = DateTimeFormatter.ofPattern("EEEEE\nd")
            return RemoteViews(context.packageName, R.layout.week_widget).apply {
                setImageViewBitmap(R.id.week_background, style.panel(width, height))
                setInt(R.id.week_background, "setImageAlpha", style.opacity * 255 / 100)
                setTextViewText(R.id.week_label, if (width < 220 && style.topic == Topic.PAYMENTS && content.counts.isNotEmpty()) "Payments · 7d" else content.label)
                setTextViewText(R.id.week_summary, content.summary)
                setTextColor(R.id.week_label, ink)
                setTextColor(R.id.week_summary, ink)
                setTextViewTextSize(R.id.week_summary, android.util.TypedValue.COMPLEX_UNIT_SP,
                    if (width < 200 || height < 65) 16f else 22f)
                setViewVisibility(R.id.week_days, if (showDays) View.VISIBLE else View.GONE)
                dayIds.forEachIndexed { i, dayId ->
                    val day = today.plusDays(i.toLong())
                    val count = content.counts.getOrNull(i) ?: 0
                    val label = day.format(formatter) + if (count > 0) "•" else ""
                    setTextViewText(dayId, if (showDays) label else "")
                    setContentDescription(dayId, if (showDays) "$day, $count due" else null)
                    setTextColor(dayId, ink)
                    setInt(dayId, "setBackgroundResource", if (i == 0) R.drawable.widget_today else 0)
                }
                setOnClickPendingIntent(R.id.week_root, PendingIntent.getActivity(context, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
}
