package com.topz.artbuddy

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Works on a reduced copy; the caller draws it at the original size, so the grid stays aligned. */
fun study(source: ImageBitmap, levels: Int, squint: Float): ImageBitmap {
    val soft = source.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
    val s = minOf(1f, 1200f / maxOf(soft.width, soft.height))
    val w = maxOf(1, (soft.width * s).toInt())
    val h = maxOf(1, (soft.height * s).toInt())
    var pixels = IntArray(w * h)
    Bitmap.createScaledBitmap(soft, w, h, true).getPixels(pixels, 0, w, 0, 0, w, h)
    val radius = (squint * 16).toInt()
    if (radius > 0) pixels = boxBlur(pixels, w, h, radius)
    posterize(pixels, levels)
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}
