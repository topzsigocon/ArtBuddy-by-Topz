package com.topz.artbuddy

import org.junit.Assert.*
import org.junit.Test

class ValueMathTest {
    @Test fun notanIsBlackOrWhite() {
        val p = intArrayOf(0xFF202020.toInt(), 0xFFE0E0E0.toInt())
        posterize(p, 2)
        assertArrayEquals(intArrayOf(0xFF000000.toInt(), -1), p)
    }
    @Test fun blurKeepsFlatColor() = assertArrayEquals(IntArray(6) { -1 }, boxBlur(IntArray(6) { -1 }, 3, 2, 2))
    @Test fun rejectsUnsafeEntries() = assertFalse(isBackupEntry("photos/../x"))
}
