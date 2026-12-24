package com.topz.artbuddy

/** Largest area of the photo with the paper's shape; pos (0..1) slides it along the spare side. */
fun cropArea(w: Float, h: Float, ratio: Float, pos: Float): FloatArray {
    val cw = minOf(w, h * ratio)
    val ch = cw / ratio
    return floatArrayOf((w - cw) * pos, (h - ch) * pos, cw, ch)
}

/** 0 -> A, 25 -> Z, 26 -> AA */
fun columnName(i: Int): String = (if (i >= 26) columnName(i / 26 - 1) else "") + ('A' + i % 26)
