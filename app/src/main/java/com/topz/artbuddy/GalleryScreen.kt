package com.topz.artbuddy

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(onOpen: (File) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photos by remember { mutableStateOf(listPhotos(context)) }
    var doomed by remember { mutableStateOf<File?>(null) }
    var message by remember { mutableStateOf("Tap to open. Press and hold to delete.") }
    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia(20)) { uris ->
        scope.launch {
            val failed = withContext(Dispatchers.IO) { uris.count { runCatching { importPhoto(context, it) }.isFailure } }
            photos = listPhotos(context)
            if (failed > 0) message = "Couldn’t add $failed photo(s). Try different files."
        }
    }
    var busy by remember { mutableStateOf(false) }
    fun run(failure: String, work: () -> String) = scope.launch {
        busy = true
        message = withContext(Dispatchers.IO) { runCatching(work).getOrDefault(failure) }
        photos = listPhotos(context)
        busy = false
    }
    val saver = rememberLauncherForActivityResult(CreateDocument("application/zip")) { uri ->
        if (uri != null) run("Backup failed. Try another location.") { backup(context, uri); "Backup saved." }
    }
    val loader = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) run("Couldn’t restore. Choose an ArtBuddy backup file.") { "Restored ${restore(context, uri)} photo(s)." }
    }
    doomed?.let { photo ->
        AlertDialog(
            onDismissRequest = { doomed = null },
            title = { Text("Delete this reference?") },
            text = { Text("Your phone’s original photo is not affected.") },
            confirmButton = {
                TextButton({ deletePhoto(context, photo); photos = listPhotos(context); doomed = null }) { Text("Delete") }
            },
            dismissButton = { TextButton({ doomed = null }) { Text("Cancel") } },
        )
    }
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(8.dp)) {
            Text("ArtBuddy by Topz", style = MaterialTheme.typography.headlineSmall)
            Text(message)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ saver.launch("artbuddy-backup.zip") }, enabled = !busy && photos.isNotEmpty()) { Text("Back up") }
                OutlinedButton({ loader.launch(arrayOf("application/zip")) }, enabled = !busy) { Text("Restore") }
            }
            LazyVerticalGrid(
                GridCells.Adaptive(110.dp),
                Modifier.weight(1f).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(photos, key = { it.name }) { photo ->
                    var thumb by remember(photo) { mutableStateOf<ImageBitmap?>(null) }
                    LaunchedEffect(photo) {
                        thumb = withContext(Dispatchers.IO) { runCatching { decode(photo, 360) }.getOrNull() }
                    }
                    Box(Modifier.aspectRatio(1f).combinedClickable(onLongClick = { doomed = photo }) { onOpen(photo) }) {
                        thumb?.let { Image(it, "Reference photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                }
            }
            Button({ picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth()) {
                Text("Add photos")
            }
        }
    }
}
