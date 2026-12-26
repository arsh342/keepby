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
            val view = WeekWidget.views(app, WidgetContent("Next 7 days", "3 due · 2 today", List(7) { 1 }), WidgetStyle(Topic.WEEK, blur = 40), 300, 140).apply(app, FrameLayout(app))
            val label = view.findViewById<TextView>(R.id.week_summary)
            assertEquals("3 due · 2 today", label.text.toString())
            WeekWidget.views(app, WidgetContent("KeepBy", "Unlock to view"), WidgetStyle(Topic.WEEK), 300, 140).reapply(app, view)
            assertEquals("Unlock to view", label.text.toString())
            assertEquals("", view.findViewById<TextView>(R.id.day_0).text.toString())
        }
    }
}
