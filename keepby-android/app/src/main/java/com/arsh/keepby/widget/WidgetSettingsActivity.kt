package com.arsh.keepby.widget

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
import androidx.core.view.isEmpty
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.ui.components.*
import com.arsh.keepby.ui.theme.KeepByTheme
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
            KeepByTheme {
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
    val transparency = rememberSliderState((100 - initial.opacity).toFloat(), 19, 0f..100f)
    val blur = rememberSliderState(initial.blur.toFloat(), 19, 0f..100f)
    val style = WidgetStyle(topic, palette, 100 - transparency.value.roundToInt(), blur.value.roundToInt(), calendar)
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PageHeading("Widget settings", leading = { BackButton(onClose, enabled = !saving) })
            Text("Preview with sample data", style = MaterialTheme.typography.bodyMedium)
            val sample = when (style.topic) {
                Topic.WEEK -> WidgetContent("Next 7 days", "3 due", listOf(1, 0, 1, 0, 0, 1, 0))
                Topic.TODAY -> WidgetContent("Today", "1 due", listOf(1, 0, 0, 0, 0, 0, 0))
                Topic.PAYMENTS -> WidgetContent("Bills & renewals · 7 days", "2 payments", listOf(0, 1, 0, 0, 1, 0, 0))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val width = maxWidth.value.roundToInt()
                val height = if (style.calendar) 148 else 86
                AndroidView(factory = { FrameLayout(it) }, modifier = Modifier.fillMaxWidth().height(height.dp),
                    update = { frame ->
                        val views = WeekWidget.views(frame.context, sample, style, width, height)
                        if (frame.isEmpty()) frame.addView(views.apply(frame.context, frame))
                        else views.reapply(frame.context, frame.getChildAt(0))
                    })
            }
            Text("Show", style = MaterialTheme.typography.titleSmall)
            KeepBySegments(Topic.entries.map { it to when (it) {
                Topic.WEEK -> "Week"
                else -> it.label
            } }, style.topic, { topic = it })
            KeepBySegments(listOf(false to "Compact", true to "Week strip"), style.calendar,
                { calendar = it })
            if (style.calendar) Text("Resize to at least 4 × 2 cells to see the week on your home screen.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Background", style = MaterialTheme.typography.titleSmall)
            KeepBySegments(Palette.entries.map { it to it.label }, style.palette, { palette = it })
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(18.dp)) {
                    Text("Transparency  ·  ${100 - style.opacity}%")
                    Slider(state = transparency, onValueChange = { transparency.value = it })
                    Text("Highlight blur  ·  ${style.blur}%")
                    Slider(state = blur, onValueChange = { blur.value = it })
                    Text("Softens the glow on the card. Your wallpaper stays sharp.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            KeepByButton({ onSave(style) }, Modifier.fillMaxWidth(), enabled = !saving) { Text("Save widget") }
        }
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
        KeepBySegments(Topic.entries.map { it to it.label }, topic, { topic = it })
        Spacer(Modifier.height(8.dp))
        KeepBySecondaryButton({ manager.requestPinAppWidget(topic.component(context), null, null) },
            Modifier.fillMaxWidth()) { Text("Add widget") }
    } else {
        Text("Hold your home screen and choose Widgets → KeepBy.")
    }
    Text("Hold a widget and choose Edit or Settings to customize it.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    widgets.entries.forEachIndexed { index, (id, default) ->
        val label = WidgetStyle.read(context, id, default).topic.label
        TextButton(onClick = {
            context.startActivity(Intent(context, WidgetSettingsActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        }) { Text("Edit widget ${index + 1} · $label") }
    }
}
