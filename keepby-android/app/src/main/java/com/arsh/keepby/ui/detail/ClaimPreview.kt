package com.arsh.keepby.ui.detail

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arsh.keepby.R
import com.arsh.keepby.ui.components.BackButton
import com.arsh.keepby.ui.components.KeepByButton
import com.arsh.keepby.ui.components.PageHeading
import com.arsh.keepby.ui.components.SystemBarFades
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ClaimPreview(file: File, close: () -> Unit, share: () -> Unit) {
    var page by rememberSaveable(file) { mutableIntStateOf(0) }
    var pages by remember(file) { mutableIntStateOf(1) }
    var failed by remember(file) { mutableStateOf(false) }
    val preview by produceState<Bitmap?>(null, file, page) {
        value = null
        failed = false
        val index = page
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                    PdfRenderer(descriptor).use { pdf ->
                        pdf.openPage(index).use { sheet ->
                            val scale = 2400f / maxOf(sheet.width, sheet.height)
                            val image = createBitmap((sheet.width * scale).toInt().coerceAtLeast(1),
                                (sheet.height * scale).toInt().coerceAtLeast(1))
                            image.eraseColor(android.graphics.Color.WHITE)
                            sheet.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            image to pdf.pageCount
                        }
                    }
                }
            }.getOrNull()
        }
        failed = rendered == null
        pages = rendered?.second ?: 1
        value = rendered?.first
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Box(Modifier.padding(horizontal = KeepByThemeTokens.pageMargin)) {
                        PageHeading(
                            title = stringResource(R.string.claim_pdf),
                            leading = { BackButton(close) },
                            trailing = { Text("${page + 1} / $pages") },
                        )
                    }
                    Box(Modifier.fillMaxWidth().weight(1f).clipToBounds(), contentAlignment = Alignment.Center) {
                        val bitmap = preview
                        when {
                            failed -> Text(stringResource(R.string.pdf_failed))
                            bitmap == null -> CircularProgressIndicator()
                            else -> key(bitmap) { ZoomablePage(bitmap, page) }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = KeepByThemeTokens.pageMargin, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (pages > 1) {
                            TextButton({ page-- }, enabled = page > 0) { Text(stringResource(R.string.pdf_previous)) }
                            TextButton({ page++ }, enabled = page + 1 < pages) { Text(stringResource(R.string.pdf_next)) }
                        }
                        KeepByButton(share, Modifier.weight(1f), enabled = preview != null) {
                            Text(stringResource(R.string.pdf_share))
                        }
                    }
                }
                SystemBarFades(Modifier.matchParentSize())
            }
        }
    }
}

@Composable
private fun ZoomablePage(bitmap: Bitmap, page: Int) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Image(
        bitmap.asImageBitmap(), stringResource(R.string.pdf_page, page + 1),
        Modifier.fillMaxSize()
            .pointerInput(bitmap) {
                detectTapGestures(onDoubleTap = {
                    zoom = if (zoom > 1f) 1f else 2f
                    offset = Offset.Zero
                })
            }
            .pointerInput(bitmap) {
                detectTransformGestures { center, pan, factor, _ ->
                    val next = (zoom * factor).coerceIn(1f, 4f)
                    val focus = center - Offset(size.width / 2f, size.height / 2f)
                    val moved = focus + (offset - focus) * (next / zoom) + pan
                    val fit = minOf(size.width.toFloat() / bitmap.width, size.height.toFloat() / bitmap.height)
                    val dx = ((bitmap.width * fit * next - size.width) / 2f).coerceAtLeast(0f)
                    val dy = ((bitmap.height * fit * next - size.height) / 2f).coerceAtLeast(0f)
                    offset = Offset(moved.x.coerceIn(-dx, dx), moved.y.coerceIn(-dy, dy))
                    zoom = next
                }
            }
            .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = offset.x
                translationY = offset.y
            },
    )
}
