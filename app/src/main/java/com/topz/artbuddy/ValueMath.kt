package com.topz.artbuddy

/** Reduces ARGB pixels to evenly spaced grays; 1 level means smooth grayscale is not changed. */
fun posterize(pixels: IntArray, levels: Int) {
    if (levels < 2) return
    for (i in pixels.indices) {
        val p = pixels[i]
        val luma = ((p shr 16 and 255) * 299 + (p shr 8 and 255) * 587 + (p and 255) * 114) / 1000
        val v = minOf(levels - 1, luma * levels / 256) * 255 / (levels - 1)
        pixels[i] = (p and 0xFF000000.toInt()) or (v * 0x010101)
    }
}

/** Two-pass box blur, returns a new array. */
fun boxBlur(src: IntArray, w: Int, h: Int, r: Int): IntArray {
    fun pass(from: IntArray, lines: Int, length: Int, lineStep: Int, step: Int): IntArray {
        val out = IntArray(from.size)
        for (line in 0 until lines) for (shift in 0..24 step 8) {
            fun at(i: Int) = from[line * lineStep + i.coerceIn(0, length - 1) * step] ushr shift and 255
            var sum = 0
            for (i in -r..r) sum += at(i)
            for (i in 0 until length) {
                val o = line * lineStep + i * step
                out[o] = out[o] or ((sum / (2 * r + 1)) shl shift)
                sum += at(i + r + 1) - at(i - r)
            }
        }
        return out
    }
    return pass(pass(src, h, w, w, 1), w, h, 1, w)
}
