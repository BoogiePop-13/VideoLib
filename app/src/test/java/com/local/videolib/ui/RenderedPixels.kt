package com.local.videolib.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import kotlin.math.roundToInt

/** Render just the tagged Compose area under Robolectric, without window PixelCopy. */
internal fun View.renderPixels(bounds: Rect): PixelMap {
    val image = Bitmap.createBitmap(bounds.width.roundToInt(), bounds.height.roundToInt(), Bitmap.Config.ARGB_8888)
    draw(Canvas(image).apply { translate(-bounds.left, -bounds.top) })
    return image.asImageBitmap().toPixelMap()
}

/** The red tile identifies one specific media ID across the actual rendered frames. */
internal fun PixelMap.redCoverBounds(minRed: Float = 0.8f): Rect {
    var left = width
    var right = 0
    var top = height
    var bottom = 0
    for (y in 0 until height) for (x in 0 until width) {
        val pixel = this[x, y]
        if (pixel.red > minRed && pixel.green < 0.15f && pixel.blue < 0.15f && pixel.alpha > 0.9f) {
            left = minOf(left, x)
            right = maxOf(right, x + 1)
            top = minOf(top, y)
            bottom = maxOf(bottom, y + 1)
        }
    }
    check(right > left && bottom > top) { "The cover disappeared" }
    return Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
}
