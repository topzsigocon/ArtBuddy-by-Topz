package com.topz.artbuddy

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.UUID

fun decode(file: File, maxSide: Int): ImageBitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        val longest = maxOf(info.size.width, info.size.height)
        if (longest > maxSide) {
            val s = maxSide.toFloat() / longest
            decoder.setTargetSize(maxOf(1, (info.size.width * s).toInt()), maxOf(1, (info.size.height * s).toInt()))
        }
    }.asImageBitmap()

/** The photo from v0.1 keeps its old settings file. */
fun prefsName(photo: File) = if (photo.name == "reference") "view" else "view_${photo.name}"

fun photoDir(context: Context) = File(context.filesDir, "photos").apply {
    mkdirs()
    val old = File(context.filesDir, "reference")
    if (old.exists()) old.renameTo(File(this, "reference"))
}

fun listPhotos(context: Context): List<File> =
    photoDir(context).listFiles().orEmpty().sortedByDescending { it.lastModified() }

fun importPhoto(context: Context, uri: Uri) {
    val temp = File(context.cacheDir, "import.tmp")
    try {
        context.contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
        decode(temp, 64) // rejects files that are not readable images
        temp.copyTo(File(photoDir(context), UUID.randomUUID().toString()))
    } finally {
        temp.delete()
    }
}

fun deletePhoto(context: Context, photo: File) {
    context.deleteSharedPreferences(prefsName(photo))
    photo.delete()
}
