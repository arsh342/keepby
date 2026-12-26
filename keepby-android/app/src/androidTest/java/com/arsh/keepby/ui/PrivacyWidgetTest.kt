package com.arsh.keepby.ui

import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.R
import com.arsh.keepby.ui.lock.LockSession
import com.arsh.keepby.ui.lock.Request
import com.arsh.keepby.widget.*
import org.junit.Assert.*
import org.junit.Test

class PrivacyWidgetTest {
    private val app = ApplicationProvider.getApplicationContext<KeepByApp>()

    @Test fun launcherGridFitsAndCentersTheAddAction() {
        val agenda = com.arsh.keepby.domain.reminder.agendaFor(emptyList(), System.currentTimeMillis())
        val density = app.resources.displayMetrics.density
        fun exact(px: Int) = android.view.View.MeasureSpec.makeMeasureSpec(px, android.view.View.MeasureSpec.EXACTLY)
        for (topic in Topic.entries) {
            val empty = agenda.content(topic, false, app)
            for (filled in listOf(false, true)) {
                val content = if (filled) empty.copy(counts = List(7) { 1 }, summary = "7 due",
                    entries = List(7) { "Mon 11 Jan · Return" }) else empty
                for (w in listOf(56, 82, 180, 276, 375, 472, 568)) {
                    InstrumentationRegistry.getInstrumentation().runOnMainSync {
                        for (h in listOf(60, 76, 130, 204, 310, 414, 530, 640)) {
                            val width = (density * w).toInt()
                            val height = (density * h).toInt()
                            val view = WeekWidget.views(app, content, WidgetStyle(topic), w, h).apply(app, FrameLayout(app))
                            view.measure(exact(width), exact(height))
                            view.layout(0, 0, width, height)
                            val key = "$topic $w x $h filled=$filled"
                            val add = view.findViewById<android.view.View>(R.id.week_add)
                            val days = view.findViewById<android.view.ViewGroup>(R.id.week_days)
                            val shape = panelShape(w, h)
                            if (shape != PanelShape.CARD && add.visibility == android.view.View.VISIBLE) {
                                val x = (add.left + add.right) / 2f
                                val y = (add.top + add.bottom) / 2f
                                val radius = minOf(width, height) / 2f
                                assertEquals(key, width - radius, x, 2f)
                                assertEquals(key, height - radius, y, 2f)
                            }
                            if (shape == PanelShape.COLUMN && topic == Topic.WEEK && h >= 310) {
                                assertEquals(key, 7, days.childCount)
                                assertFalse(key, (days.getChildAt(0) as TextView).text.contains('\n'))
                            }
                            if (shape == PanelShape.CARD) {
                                val actions = view.findViewById<android.view.View>(R.id.widget_actions)
                                if (actions.visibility == android.view.View.VISIBLE) {
                                    assertTrue(key, actions.bottom <= height && actions.height >= 47 * density)
                                }
                                if (w == 180 && h == 204 && topic == Topic.WEEK) {
                                    assertEquals(key, android.view.View.VISIBLE, days.visibility)
                                    assertEquals(key, android.view.View.VISIBLE, actions.visibility)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun compactWidgetsRespectLanguageAndLock() {
        val agenda = com.arsh.keepby.domain.reminder.agendaFor(emptyList(), System.currentTimeMillis())
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for ((language, expected) in mapOf("hi" to "कुछ बाकी नहीं", "es" to "Nada pendiente")) {
                val config = android.content.res.Configuration(app.resources.configuration)
                config.setLocale(java.util.Locale.forLanguageTag(language))
                val context = app.createConfigurationContext(config)
                val style = WidgetStyle(Topic.WEEK)
                val content = agenda.content(style.topic, false, context)
                assertEquals(expected, content.summary)
                for ((width, height) in listOf(444 to 80, 80 to 444)) {
                    val view = WeekWidget.views(context, content, style, width, height).apply(context, FrameLayout(context))
                    val days = view.findViewById<android.view.ViewGroup>(R.id.week_days)
                    assertEquals(7, days.childCount)
                    val locked = agenda.content(style.topic, true, context)
                    WeekWidget.views(context, locked, style, width, height).reapply(context, view)
                    assertEquals(0, days.childCount)
                    assertEquals(android.view.View.GONE, view.findViewById<android.view.View>(R.id.week_add).visibility)
                    assertFalse(view.findViewById<TextView>(R.id.week_summary).text.contains("0"))
                }
            }
        }
    }

    @Test fun unlockingRequiresPendingRequestAndExpiresOnBackground() {
        val session = LockSession(app)
        session.authenticated()
        assertFalse(session.unlocked)
        session.pending = Request.OPEN
        session.authenticated()
        assertTrue(session.unlocked)
        session.background()
        session.authenticated()
        assertFalse(session.unlocked)
    }

    @Test fun widgetCanReplaceCountsWithLockedMessage() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view = WeekWidget.views(app, WidgetContent("Next 7 days", "3 due · 2 today", List(7) { 1 }, listOf("Today", "Bills"), listOf("Monday")), WidgetStyle(Topic.WEEK, blur = 40), 350, 360).apply(app, FrameLayout(app))
            val stats = view.findViewById<android.view.ViewGroup>(R.id.widget_stats)
            val rows = view.findViewById<android.view.ViewGroup>(R.id.widget_upcoming)
            assertEquals(2, stats.childCount)
            assertEquals(1, rows.childCount)
            val grid = view.findViewById<android.view.ViewGroup>(R.id.widget_grid)
            val agenda = com.arsh.keepby.domain.reminder.agendaFor(emptyList(), System.currentTimeMillis())
            WeekWidget.views(app, agenda.content(Topic.WEEK, locked = false),
                WidgetStyle(Topic.WEEK), 375, 530).reapply(app, view)
            assertEquals(4, stats.childCount)
            assertEquals(0, rows.childCount)
            assertTrue(grid.childCount in 5..7)
            val density = app.resources.displayMetrics.density
            val width = (375 * density).toInt()
            val height = (530 * density).toInt()
            fun exact(px: Int) = android.view.View.MeasureSpec.makeMeasureSpec(px, android.view.View.MeasureSpec.EXACTLY)
            view.measure(exact(width), exact(height))
            view.layout(0, 0, width, height)
            assertTrue(grid.height >= 200 * density)
            assertTrue(grid.getChildAt(0).height > 0)
            val actions = view.findViewById<android.view.View>(R.id.widget_actions)
            assertEquals((16 * density).toInt(), height - actions.bottom)
            assertTrue(grid.bottom <= stats.top && stats.bottom <= actions.top)
            if (InstrumentationRegistry.getArguments().getString("previewWidget") == "true") {
                val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                view.draw(android.graphics.Canvas(bitmap))
                java.io.File(app.cacheDir, "tall-preview.png").outputStream().use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
            }
            val label = view.findViewById<TextView>(R.id.week_summary)
            assertEquals("Nothing due", label.text.toString())
            WeekWidget.views(app, WidgetContent("KeepBy", "Unlock to view"), WidgetStyle(Topic.WEEK), 300, 140).reapply(app, view)
            assertEquals(0, grid.childCount)
            assertEquals(0, stats.childCount)
            assertEquals(0, rows.childCount)
            assertEquals("Unlock to view", label.text.toString())
            assertEquals("", view.findViewById<TextView>(R.id.day_0).text.toString())
        }
    }
}
