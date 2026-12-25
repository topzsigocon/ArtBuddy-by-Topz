package com.topz.artbuddy

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONObject

private val entryName = Regex("(photos|settings)/(reference|[0-9a-f-]{36})")
private val intKeys = setOf("lock", "cellCm", "levels")

fun isBackupEntry(name: String) = entryName.matches(name)

fun backup(context: Context, uri: Uri) {
    ZipOutputStream(context.contentResolver.openOutputStream(uri, "wt")!!).use { zip ->
        for (photo in listPhotos(context)) {
            zip.putNextEntry(ZipEntry("photos/${photo.name}").apply { time = photo.lastModified() })
            photo.inputStream().use { it.copyTo(zip) }
            val prefs = context.getSharedPreferences(prefsName(photo), Context.MODE_PRIVATE)
            zip.putNextEntry(ZipEntry("settings/${photo.name}"))
            zip.write(JSONObject(prefs.all).toString().toByteArray())
        }
    }
}

/** Unpacks everything first, so a damaged file changes nothing. Returns the photo count. */
fun restore(context: Context, uri: Uri): Int {
    val temp = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
    try {
        ZipInputStream(context.contentResolver.openInputStream(uri)!!).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(isBackupEntry(entry.name)) { "Not an ArtBuddy backup" }
                val file = File(temp, entry.name)
                file.parentFile!!.mkdirs()
                file.outputStream().use { zip.copyTo(it) }
                if (entry.time > 0) file.setLastModified(entry.time)
            }
        }
        val photos = File(temp, "photos").listFiles().orEmpty()
        require(photos.isNotEmpty()) { "Empty backup" }
        val settings = photos.associateWith { photo ->
            decode(photo, 64)
            File(temp, "settings/${photo.name}").takeIf { it.exists() }?.let { JSONObject(it.readText()) }
        }
        for ((photo, json) in settings) {
            val target = File(photoDir(context), photo.name)
            photo.copyTo(target, overwrite = true)
            target.setLastModified(photo.lastModified())
            if (json == null) continue
            val edit = context.getSharedPreferences(prefsName(target), Context.MODE_PRIVATE).edit().clear()
            for (key in json.keys()) {
                if (key in intKeys) edit.putInt(key, json.getInt(key))
                else edit.putFloat(key, json.getDouble(key).toFloat())
            }
            edit.apply()
        }
        return photos.size
    } finally {
        temp.deleteRecursively()
    }
}
