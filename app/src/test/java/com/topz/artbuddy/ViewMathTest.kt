package com.topz.artbuddy

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewMathTest {
    @Test fun zoomKeepsFocusFixed() = assertEquals(50f, panAfterZoom(50f, 50f, 2f, 0f), 0.001f)
    @Test fun panIsAdded() = assertEquals(15f, panAfterZoom(10f, 0f, 1f, 5f), 0.001f)
}
