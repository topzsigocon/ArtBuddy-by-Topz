package com.topz.artbuddy

import org.junit.Assert.*
import org.junit.Test

class PaperMathTest {
    @Test fun cropKeepsPaperShape() = assertArrayEquals(floatArrayOf(50f, 0f, 100f, 100f), cropArea(200f, 100f, 1f, 0.5f), 0.001f)
    @Test fun namesColumns() = assertEquals(listOf("A", "Z", "AA"), listOf(0, 25, 26).map(::columnName))
}
