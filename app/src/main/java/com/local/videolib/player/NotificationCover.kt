package com.local.videolib.player

import kotlin.math.pow
import kotlin.math.roundToInt

private val notificationTone = IntArray(256) { ((it / 255.0).pow(1.10) * 255).roundToInt() }

/** Separate pixels so notification rendering never changes a library thumbnail. */
internal fun notificationCoverPixels(source: IntArray): IntArray = IntArray(source.size) { index ->
    val pixel = source[index]
    val alpha = (pixel ushr 24) / 255.0
    val red = ((pixel ushr 16) and 255) * alpha
    val green = ((pixel ushr 8) and 255) * alpha
    val blue = (pixel and 255) * alpha
    val luma = red * .2126 + green * .7152 + blue * .0722
    fun channel(value: Double): Int = notificationTone[(luma + (value - luma) * 1.06).roundToInt().coerceIn(0, 255)]
    // Mild, notification-only compensation for One UI's washed-out background composition.
    // Preserve black and white; never attempt to cancel a system overlay with an exposure offset.
    (0xff000000.toInt() or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue))
}
