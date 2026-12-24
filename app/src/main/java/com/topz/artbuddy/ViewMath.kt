package com.topz.artbuddy

/** New pan offset (one axis) that keeps the point under the fingers fixed while zooming. */
fun panAfterZoom(offset: Float, focus: Float, ratio: Float, pan: Float): Float =
    (offset - focus) * ratio + focus + pan
