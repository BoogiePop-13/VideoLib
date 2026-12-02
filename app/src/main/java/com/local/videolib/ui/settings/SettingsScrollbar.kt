package com.local.videolib.ui.settings

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

/** Measures the painted thumb once per binding so card edges follow its visible contour. */
internal fun RecyclerView.applySettingsScrollbarStyle(accentColor: Int): Int {
    val current = verticalScrollbarThumbDrawable ?: return 0
    val scrollbar = current as? SettingsScrollbarThumb ?: SettingsScrollbarThumb(this, current.mutate())
    val thumb = scrollbar.thumb
    thumb.setTint(accentColor)
    if (current !== scrollbar) verticalScrollbarThumbDrawable = scrollbar
    isScrollbarFadingEnabled = true
    val width = verticalScrollbarWidth
    if (width <= 0) return 0

    val height = maxOf(thumb.intrinsicHeight, width * 2)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(width)
    val previousBounds = Rect(thumb.bounds)
    val previousAlpha = thumb.alpha
    try {
        thumb.alpha = 255
        thumb.setBounds(0, 0, width, height)
        thumb.draw(Canvas(bitmap))
        bitmap.getPixels(pixels, 0, width, 0, height / 2, width, 1)
    } finally {
        thumb.bounds = previousBounds
        thumb.alpha = previousAlpha
        bitmap.recycle()
    }

    val peakAlpha = pixels.maxOf { Color.alpha(it) }
    if (peakAlpha == 0) return 0
    // Half-coverage locates the optical edge through the anti-aliased fringe.
    val scrollbarOnLeft = verticalScrollbarPosition == View.SCROLLBAR_POSITION_LEFT ||
        (verticalScrollbarPosition == View.SCROLLBAR_POSITION_DEFAULT && layoutDirection == View.LAYOUT_DIRECTION_RTL)
    return if (scrollbarOnLeft) {
        pixels.indexOfLast { Color.alpha(it) * 2 >= peakAlpha } + 1
    } else {
        width - pixels.indexOfFirst { Color.alpha(it) * 2 >= peakAlpha }
    }
}

/** Keeps SESL's optical horizontal edge and moves its native scroll progress into the list viewport. */
private class SettingsScrollbarThumb(private val list: RecyclerView, val thumb: Drawable) :
    DrawableWrapper(thumb) {
    override fun draw(canvas: Canvas) {
        val height = list.height
        val trackHeight = height - list.paddingTop - list.paddingBottom
        if (trackHeight <= 0) return
        val scale = trackHeight.toFloat() / height
        val original = bounds
        val top = list.paddingTop + (original.top * scale).roundToInt()
        val bottom = list.paddingTop + (original.bottom * scale).roundToInt()
        thumb.setBounds(original.left, top, original.right, bottom)
        thumb.draw(canvas)
    }
}
