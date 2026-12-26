package com.arsh.keepby.ui

import com.arsh.keepby.domain.reminder.agendaFor
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.core.model.*
import com.arsh.keepby.data.prefs.UserSettingsSnapshot
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import com.arsh.keepby.ui.capture.*
import com.arsh.keepby.ui.home.*
import com.arsh.keepby.ui.navigation.FloatingTabs
import com.arsh.keepby.ui.settings.*
import com.arsh.keepby.ui.theme.KeepByTheme
import com.arsh.keepby.ui.vault.*
import com.arsh.keepby.widget.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import org.junit.*
import java.io.File
import java.time.*

/** Optional store captures. Uses sample records in memory without requesting ads or writing to the Vault. */
class StorePreviewTest {
    @get:Rule val compose = createComposeRule()

    @Test fun capture() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("store") == "true")
        val adaptive = InstrumentationRegistry.getArguments().getString("adaptive") == "true"
        val app = ApplicationProvider.getApplicationContext<KeepByApp>()
        val day = LocalDate.of(2027, 1, 11)
        val zone = ZoneId.systemDefault()
        val now = day.atTime(9, 30).atZone(zone).toInstant().toEpochMilli()
        fun item(title: String, category: CaptureCategory, days: Long, cost: Long? = null): CaptureSummary {
            val expiry = DeadlinePolicy.manualDeadline(day.plusDays(days), null, zone)
            return CaptureSummary(title, title, null, category, DeadlinePolicy.status(category, expiry, now),
                null, cost, cost?.let { "INR" }, expiry, 0, now)
        }
        val records = listOf(
            item("Trail running shoes", CaptureCategory.RETURN_REFUND, 0),
            item("Home internet", CaptureCategory.BILL, 1, 79900).copy(
                schedule = com.arsh.keepby.domain.reminder.RepeatSchedule(day.plusDays(1).minusMonths(1),
                    com.arsh.keepby.domain.reminder.RepeatUnit.MONTH, 1)),
            item("Studio headphones", CaptureCategory.WARRANTY, 3),
            item("Film festival", CaptureCategory.EVENT_TICKET, 4),
            item("Reading club", CaptureCategory.SUBSCRIPTION, 6, 29900),
            item("Weekend voucher", CaptureCategory.COUPON, 8),
            item("Electricity", CaptureCategory.BILL, 10, 168000),
            item("Coffee machine", CaptureCategory.WARRANTY, 84),
            item("Travel camera", CaptureCategory.WARRANTY, 246),

        )
        val agenda = agendaFor(records, now)
        if (!adaptive) InstrumentationRegistry.getInstrumentation().runOnMainSync {
            fun panel(name: String, w: Int, h: Int, style: WidgetStyle, empty: Boolean = false) {
                val density = app.resources.displayMetrics.density
                val width = (w * density).toInt()
                val height = (h * density).toInt()
                val source = if (empty) agendaFor(emptyList(), now) else agenda
                val view = WeekWidget.views(app, source.content(style.topic, false, app), style, w, h, day)
                    .apply(app, android.widget.FrameLayout(app))
                fun exact(px: Int) = android.view.View.MeasureSpec.makeMeasureSpec(px, android.view.View.MeasureSpec.EXACTLY)
                view.measure(exact(width), exact(height))
                view.layout(0, 0, width, height)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                view.draw(android.graphics.Canvas(bitmap))
                File(app.cacheDir, "store-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
            panel("square", 180, 204, WidgetStyle(Topic.WEEK), empty = true)
            panel("tall", 180, 530, WidgetStyle(Topic.WEEK))
            panel("tallcompact", 180, 530, WidgetStyle(Topic.PAYMENTS), empty = true)
            panel("thin", 82, 530, WidgetStyle(Topic.WEEK), empty = true)
            panel("wide", 375, 76, WidgetStyle(Topic.WEEK))
            panel("widgetrow", 375, 76, WidgetStyle(Topic.PAYMENTS, Palette.NIGHT))
            panel("widgetcolumn", 80, 444, WidgetStyle(Topic.WEEK, Palette.LIGHT))
            panel("widgetcard", 375, 205, WidgetStyle(Topic.WEEK))
            panel("widgetmonth", 375, 530, WidgetStyle(Topic.WEEK))
        }
        var screen by mutableStateOf("home")
        var filter by mutableStateOf<CaptureCategory?>(null)
        var dark by mutableStateOf(false)
        compose.setContent {
            KeepByTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val wide = maxWidth >= 600.dp && maxHeight >= 360.dp
                        val bottom = com.arsh.keepby.ui.components.screenEdges().calculateBottomPadding()
                        val haze = remember { HazeState() }
                        Box(Modifier.fillMaxSize().hazeSource(haze)) {
                        when (screen) {
                            "home" -> HomeScreen(agenda, 0, wide, {},
                                {}, { screen = "insights" }, { screen = "calendar" }, {}, {}, {}, null)
                            "calendar" -> CalendarScreen(agenda, { screen = "home" }, {}, {})
                            "insights" -> InsightsScreen(agenda, app.container.repository, { screen = "home" }, {})
                            "vault" -> VaultScreen(VaultUiState(category = filter, records = records, now = now, loading = false),
                                false, wide, {}, false, {}, null, {}, { filter = it }, {}, adBanner = null)
                            "add" -> QuickAddScreen(SaveState.Ready, {}, day.plusDays(6).toEpochDay(), onBack = { screen = "home" })
                            "widget" -> WidgetEditor(WidgetStyle(Topic.WEEK), false, {}, {})
                            "settings" -> SettingsScreen(SettingsUiState(UserSettingsSnapshot(weeklyDay = 1)), false, {}, {},
                                app.container.notificationHelper, {}, {}, {}, {}, { _, _, _ -> }, {}, { _, _ -> },
                                { _, _, _ -> }, {}, {}, {})
                        }
                        }
                        val index = listOf("home", "", "vault", "settings").indexOf(screen)
                        if (index == 0 || index == 2) com.arsh.keepby.ui.navigation.AddButton(
                            Modifier.align(Alignment.BottomEnd).padding(end = if (wide) 76.dp else 12.dp,
                                bottom = bottom + if (wide) 12.dp else 70.dp)
                        ) { screen = "add" }
                        if (wide && index >= 0) com.arsh.keepby.ui.navigation.FloatingSearch({},
                            Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = bottom + 12.dp))
                        if (index >= 0) FloatingTabs(index, wide, haze, {},
                            if (wide) Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = bottom + 76.dp)
                            else Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp).padding(bottom = bottom + 2.dp))
                    }
                }
            }
        }
        fun shot(name: String) {
            compose.waitForIdle()
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            File(app.cacheDir, "store-$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        if (adaptive) {
            shot("home")
            compose.runOnIdle { screen = "vault" }
            shot("vault")
            compose.runOnIdle { screen = "calendar" }
            shot("calendar")
            compose.runOnIdle { screen = "insights" }
            compose.onNodeWithText("Monthly recap").performClick()
            shot("monthly")
            compose.runOnIdle { dark = true; screen = "home" }
            shot("dark")
            return
        }
        shot("home")
        compose.onNodeWithContentDescription("Thursday, 14 January, 1 due").performClick()
        shot("filtered")
        compose.onNodeWithText("Show all").performClick()
        compose.onNodeWithContentDescription("Monthly calendar").performClick()
        shot("calendar")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Insights").performClick()
        shot("weekly")
        compose.onNodeWithText("Monthly recap").performClick()
        shot("monthly")
        compose.runOnIdle { screen = "vault" }
        shot("vault")
        compose.onAllNodesWithText("Warranty").onFirst().performClick()
        shot("warranty")
        compose.runOnIdle { screen = "add" }
        shot("add")
        compose.onNodeWithText("Category").performClick()
        compose.onNodeWithText("Subscription").performScrollTo().performClick()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Reading club")
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("299")
        compose.onAllNodes(hasSetTextAction())[2].performTextReplacement("INR")
        compose.onAllNodes(hasSetTextAction())[2].performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.OnImeAction)
        compose.onNodeWithText("Save deadline").performScrollTo()
        shot("subscription")
        compose.onNodeWithText("Alert").performClick()
        compose.onNodeWithText("3 days before").performScrollTo().performClick()
        shot("alert")
        compose.runOnIdle { screen = "home" }
        compose.runOnIdle { screen = "settings" }
        compose.onNodeWithText("Snooze for").performScrollTo()
        compose.onNodeWithText("Digest time").performScrollTo()
        shot("settings")
        compose.runOnIdle { screen = "widget" }
        compose.onNodeWithText("Save widget").performScrollTo()
        shot("widget")
        compose.onNodeWithText("Payments").performClick()
        shot("payments")
        compose.onNodeWithText("Night").performClick()
        shot("night")
        compose.runOnIdle { dark = true; screen = "home" }
        shot("dark")
    }
}
