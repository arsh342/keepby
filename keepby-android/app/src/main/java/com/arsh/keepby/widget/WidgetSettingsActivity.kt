package com.arsh.keepby.widget

import com.arsh.keepby.R
import androidx.compose.ui.res.stringResource
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.ui.components.*
import com.arsh.keepby.ui.theme.KeepByTheme
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class WidgetSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result)
        val default = pinned(this)[id] ?: return finish()
        val initial = WidgetStyle.read(this, id, default)
        enableEdgeToEdge()
        setContent {
            val settings by (application as KeepByApp).container.prefsStore.settingsFlow.collectAsStateWithLifecycle(null)
            val dark = when (settings?.themeMode) {
                "dark" -> true
                "light" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            SideEffect {
                val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
            KeepByTheme(darkTheme = dark) {
                var saving by remember { mutableStateOf(false) }
                WidgetEditor(initial, saving, { finish() }) { style ->
                    if (!saving) {
                        saving = true
                        lifecycleScope.launch {
                            val app = application as KeepByApp
                            withContext(Dispatchers.IO) {
                                style.save(app, id)
                                WeekWidget.update(app)
                            }
                            WeekWidget.observeIfPinned(app)
                            setResult(RESULT_OK, result)
                            finish()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetEditor(initial: WidgetStyle, saving: Boolean, onClose: () -> Unit, onSave: (WidgetStyle) -> Unit) {
    var topic by rememberSaveable { mutableStateOf(initial.topic) }
    var palette by rememberSaveable { mutableStateOf(initial.palette) }
    var calendar by rememberSaveable { mutableStateOf(initial.calendar) }
    val percent = 0f..100f
    val transparency = rememberSliderState((100 - initial.opacity).toFloat(), 19, percent)
    val blur = rememberSliderState(initial.blur.toFloat(), 19, percent)
    val style = WidgetStyle(topic, palette, 100 - transparency.value.roundToInt(), blur.value.roundToInt(), calendar)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(KeepByThemeTokens.pageMargin),
            verticalArrangement = Arrangement.spacedBy(KeepByThemeTokens.sectionGap)) {
            PageHeading(stringResource(R.string.widget_settings), leading = { BackButton(onClose, enabled = !saving) })
            Text(stringResource(R.string.sample_preview), style = MaterialTheme.typography.bodyMedium)
            val sample = when (style.topic) {
                Topic.WEEK -> WidgetContent(stringResource(R.string.week_name), stringResource(R.string.week_sample), listOf(1, 0, 1, 0, 0, 1, 0))
                Topic.TODAY -> WidgetContent(stringResource(R.string.today), stringResource(R.string.today_sample), listOf(1, 0, 0, 0, 0, 0, 0))
                Topic.PAYMENTS -> WidgetContent(stringResource(R.string.payment_week), stringResource(R.string.payments_sample), listOf(0, 1, 0, 0, 1, 0, 0))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val width = maxWidth.value.roundToInt()
                val height = if (style.calendar) 184 else 90
                AndroidView(factory = { FrameLayout(it) }, modifier = Modifier.fillMaxWidth().height(height.dp),
                    update = { frame ->
                        val views = WeekWidget.views(frame.context, sample, style, width, height)
                        // RemoteViews can only reapply actions to the same layout.
                        if (frame.tag != views.layoutId) {
                            frame.removeAllViews()
                            frame.addView(views.apply(frame.context, frame))
                            frame.tag = views.layoutId
                        } else {
                            views.reapply(frame.context, frame.getChildAt(0))
                        }
                    })
            }
            Text(stringResource(R.string.show_layout), style = MaterialTheme.typography.titleSmall)
            KeepBySegments(Topic.entries.map { it to when (it) {
                Topic.WEEK -> stringResource(R.string.week_short)
                else -> stringResource(it.labelRes)
            } }, style.topic, { topic = it })
            KeepBySegments(listOf(false to stringResource(R.string.compact), true to stringResource(R.string.week_strip)), style.calendar,
                { calendar = it })
            Text(stringResource(R.string.background), style = MaterialTheme.typography.titleSmall)
            KeepBySegments(Palette.entries.map { it to stringResource(it.labelRes) }, style.palette, { palette = it })
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(stringResource(R.string.transparency) + "  ·  ${100 - style.opacity}%")
                    KeepBySlider(stringResource(R.string.transparency), transparency, percent, enabled = !saving)
                    Text(stringResource(R.string.blur) + "  ·  ${style.blur}%")
                    KeepBySlider(stringResource(R.string.blur), blur, percent, enabled = !saving)
                }
            }
            KeepByButton({ onSave(style) }, Modifier.fillMaxWidth(), enabled = !saving) { Text(stringResource(R.string.save_widget)) }
        }
        SystemBarFades(Modifier.fillMaxSize())
    }
}

@Composable
internal fun WidgetControls(context: Context) {
    var topic by remember { mutableStateOf(Topic.WEEK) }
    var widgets by remember { mutableStateOf(pinned(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        widgets = pinned(context)
        onPauseOrDispose {}
    }
    val manager = AppWidgetManager.getInstance(context)
    if (android.os.Build.VERSION.SDK_INT >= 26 && manager.isRequestPinAppWidgetSupported) {
        KeepBySegments(Topic.entries.map { it to stringResource(it.labelRes) }, topic, { topic = it })
        Spacer(Modifier.height(8.dp))
        KeepBySecondaryButton({ manager.requestPinAppWidget(topic.component(context), null, null) },
            Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_widget)) }
    } else {
        Text(stringResource(R.string.widget_help))
    }
    widgets.entries.forEachIndexed { index, (id, default) ->
        val label = stringResource(WidgetStyle.read(context, id, default).topic.labelRes)
        TextButton(onClick = {
            context.startActivity(Intent(context, WidgetSettingsActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        }) { Text(stringResource(R.string.edit_widget, index + 1, label)) }
    }
}
