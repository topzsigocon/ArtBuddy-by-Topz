package com.topz.artbuddy

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Canvas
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Lock(val label: String) { OFF("Unlocked"), ZOOM("Zoom locked"), FULL("Full lock") }

private fun decode(file: File): ImageBitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        val longest = max(info.size.width, info.size.height)
        if (longest > 4096) {
            val s = 4096f / longest
            decoder.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
        }
    }.asImageBitmap()

/** Copies the picked photo into app storage; the old one survives if this fails. */
private fun importPhoto(context: Context, uri: Uri, target: File): ImageBitmap {
    val temp = File(context.cacheDir, "import.tmp")
    context.contentResolver.openInputStream(uri)!!.use { input ->
        temp.outputStream().use { input.copyTo(it) }
    }
    val bitmap = decode(temp)
    temp.copyTo(target, overwrite = true)
    temp.delete()
    return bitmap
}

@Composable
fun ViewerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("view", Context.MODE_PRIVATE) }
    val photo = remember { File(context.filesDir, "reference") }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var zoom by remember { mutableFloatStateOf(prefs.getFloat("zoom", 1f)) }
    var x by remember { mutableFloatStateOf(prefs.getFloat("x", 0f)) }
    var y by remember { mutableFloatStateOf(prefs.getFloat("y", 0f)) }
    var lock by remember { mutableStateOf(Lock.entries[prefs.getInt("lock", 0)]) }
    var columns by remember { mutableIntStateOf(prefs.getInt("columns", 0)) }
    var gray by remember { mutableStateOf(false) }
    var mirror by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun reset() { zoom = 1f; x = 0f; y = 0f }

    LaunchedEffect(Unit) {
        if (photo.exists()) image = withContext(Dispatchers.IO) { runCatching { decode(photo) }.getOrNull() }
    }
    LaunchedEffect(zoom, x, y, lock, columns) {
        prefs.edit().putFloat("zoom", zoom).putFloat("x", x).putFloat("y", y)
            .putInt("lock", lock.ordinal).putInt("columns", columns).apply()
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { importPhoto(context, uri, photo) } }
                .onSuccess { image = it; error = null; lock = Lock.OFF; reset() }
                .onFailure { error = "Couldn’t open that photo. Try another one." }
        }
    }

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
                            bitmap,
                            dstOffset = IntOffset(left.toInt(), top.toInt()),
                            dstSize = IntSize(w.toInt(), h.toInt()),
                            colorFilter = if (gray) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
                        )
                    }
                    if (columns > 0) {
                        val cell = w / columns // square cells, anchored to the photo
                        val color = Color(0xFFF2C14E)
                        for (i in 0..columns) drawLine(color, Offset(left + i * cell, top), Offset(left + i * cell, top + h), 2f)
                        var gy = 0f
                        while (gy <= h) {
                            drawLine(color, Offset(left, top + gy), Offset(left + w, top + gy), 2f)
                            gy += cell
                        }
                    }
                }
                if (image == null) Text("Add a reference photo to start.")
            }
            error?.let { Text(it, Modifier.padding(horizontal = 16.dp), MaterialTheme.colorScheme.error) }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(8.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                Button({ picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) { Text("Open photo") }
                FilledTonalButton({ lock = Lock.entries[(lock.ordinal + 1) % 3] }) { Text(lock.label) }
                FilledTonalButton({ columns = if (columns >= 12) 0 else columns + 2 }) {
                    Text(if (columns == 0) "Grid off" else "Grid $columns")
                }
                FilterChip(gray, { gray = !gray }, { Text("Grayscale") })
                FilterChip(mirror, { mirror = !mirror }, { Text("Mirror") })
                TextButton(::reset, enabled = lock == Lock.OFF) { Text("Reset view") }
            }
        }
    }
}
