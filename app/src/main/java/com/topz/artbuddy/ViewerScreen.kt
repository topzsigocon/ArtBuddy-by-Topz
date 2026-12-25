package com.topz.artbuddy

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class Lock(val label: String) { OFF("Unlocked"), ZOOM("Zoom locked"), FULL("Full lock") }

@Composable
fun ViewerScreen(photo: File, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(prefsName(photo), Context.MODE_PRIVATE) }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var zoom by remember { mutableFloatStateOf(prefs.getFloat("zoom", 1f)) }
    var x by remember { mutableFloatStateOf(prefs.getFloat("x", 0f)) }
    var y by remember { mutableFloatStateOf(prefs.getFloat("y", 0f)) }
    var lock by remember { mutableStateOf(Lock.entries[prefs.getInt("lock", 0)]) }
    var paperW by remember { mutableFloatStateOf(prefs.getFloat("paperW", 0f)) }
    var paperH by remember { mutableFloatStateOf(prefs.getFloat("paperH", 0f)) }
    var cellCm by remember { mutableIntStateOf(prefs.getInt("cellCm", 3)) }
    var cropPos by remember { mutableFloatStateOf(prefs.getFloat("cropPos", 0.5f)) }
    var levels by remember { mutableIntStateOf(prefs.getInt("levels", 0)) }
    var squint by remember { mutableFloatStateOf(prefs.getFloat("squint", 0f)) }
    var shown by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(image, levels, squint) {
        val source = image
        shown = if (source == null || (levels == 0 && squint == 0f)) source else {
            delay(80)
            withContext(Dispatchers.Default) { study(source, levels, squint) }
        }
    }
    var choosing by remember { mutableStateOf(false) }
    var gray by remember { mutableStateOf(false) }
    var mirror by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun reset() { zoom = 1f; x = 0f; y = 0f }

    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) {
        image = withContext(Dispatchers.IO) { runCatching { decode(photo, 4096) }.getOrNull() }
        if (image == null) error = "Couldn’t open this photo. Go back and add it again."
    }
    LaunchedEffect(zoom, x, y, lock, paperW, paperH, cellCm, cropPos, levels, squint) {
        prefs.edit().putFloat("zoom", zoom).putFloat("x", x).putFloat("y", y).putInt("lock", lock.ordinal)
            .putFloat("paperW", paperW).putFloat("paperH", paperH).putInt("cellCm", cellCm)
            .putFloat("cropPos", cropPos).putInt("levels", levels).putFloat("squint", squint).apply()
    }
    if (choosing) PaperDialog({ choosing = false }) { w, h -> paperW = w; paperH = h; choosing = false }

    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), Alignment.Center) {
                Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, gesture, _ ->
                        if (lock == Lock.FULL) return@detectTransformGestures
                        val next = if (lock == Lock.OFF) (zoom * gesture).coerceIn(0.5f, 12f) else zoom
                        val ratio = next / zoom
                        x = panAfterZoom(x, centroid.x - size.width / 2f, ratio, pan.x)
                        y = panAfterZoom(y, centroid.y - size.height / 2f, ratio, pan.y)
                        zoom = next
                    }
                }) {
                    val bitmap = image ?: return@Canvas
                    // One scale for both axes, so proportions never change.
                    val s = min(size.width / bitmap.width, size.height / bitmap.height) * zoom
                    val w = bitmap.width * s
                    val h = bitmap.height * s
                    val left = (size.width - w) / 2 + x
                    val top = (size.height - h) / 2 + y
                    scale(if (mirror) -1f else 1f, 1f, Offset(left + w / 2, top + h / 2)) {
                        drawImage(
                            shown ?: bitmap,
                            dstOffset = IntOffset(left.toInt(), top.toInt()),
                            dstSize = IntSize(w.toInt(), h.toInt()),
                            colorFilter = if (gray) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
                        )
                    }
                    if (paperW > 0f) {
                        val wide = bitmap.width > bitmap.height
                        val mmW = if (wide) max(paperW, paperH) else min(paperW, paperH)
                        val mmH = if (wide) min(paperW, paperH) else max(paperW, paperH)
                        val (cx, cy, cw, ch) = cropArea(w, h, mmW / mmH, cropPos)
                        val l = left + if (mirror) w - cx - cw else cx
                        val t = top + cy
                        clipRect(l, t, l + cw, t + ch, ClipOp.Difference) {
                            drawRect(Color(0xB0000000), Offset(left, top), Size(w, h))
                        }
                        val cell = cellCm * 10f / mmW * cw
                        val color = Color(0xFFF2C14E)
                        val text = android.graphics.Paint().apply {
                            this.color = android.graphics.Color.WHITE
                            textSize = 12.dp.toPx()
                            setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK)
                        }
                        var i = 0
                        while (i * cell < cw - 1f) {
                            val gx = l + i * cell
                            drawLine(color, Offset(gx, t), Offset(gx, t + ch), 2f)
                            drawContext.canvas.nativeCanvas.drawText(columnName(i), gx + 6f, t - 8f, text)
                            i++
                        }
                        var j = 0
                        while (j * cell < ch - 1f) {
                            val gy = t + j * cell
                            drawLine(color, Offset(l, gy), Offset(l + cw, gy), 2f)
                            drawContext.canvas.nativeCanvas.drawText("${j + 1}", l - text.textSize * 1.5f, gy + text.textSize, text)
                            j++
                        }
                        drawLine(color, Offset(l + cw, t), Offset(l + cw, t + ch), 2f)
                        drawLine(color, Offset(l, t + ch), Offset(l + cw, t + ch), 2f)
                    }
                }
                if (image == null && error == null) CircularProgressIndicator()
            }
            error?.let { Text(it, Modifier.padding(horizontal = 16.dp), MaterialTheme.colorScheme.error) }
            if (paperW > 0f) Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Slide to position the paper crop")
                Slider(cropPos, { cropPos = it }, enabled = lock == Lock.OFF)
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Squint")
                Slider(squint, { squint = it })
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(8.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                Button(onBack) { Text("Gallery") }
                FilledTonalButton({ lock = Lock.entries[(lock.ordinal + 1) % 3] }) { Text(lock.label) }
                FilledTonalButton({ choosing = true }, enabled = lock == Lock.OFF) { Text("Paper") }
                if (paperW > 0f) FilledTonalButton({ cellCm = if (cellCm >= 5) 1 else cellCm + 1 }, enabled = lock == Lock.OFF) {
                    Text("Cell $cellCm cm")
                }
                FilledTonalButton({ levels = when (levels) { 0 -> 2; 2 -> 3; 9 -> 0; else -> levels + 2 } }) {
                    Text(if (levels == 0) "Values off" else "Values $levels")
                }
                FilterChip(gray, { gray = !gray }, { Text("Grayscale") })
                FilterChip(mirror, { mirror = !mirror }, { Text("Mirror") })
                TextButton(::reset, enabled = lock == Lock.OFF) { Text("Reset view") }
            }
        }
    }
}
