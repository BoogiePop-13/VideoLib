package com.local.videolib.ui.settings

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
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

/** Adds a touch target to the same native thumb already drawn by RecyclerView. */
internal fun RecyclerView.attachSettingsScrollbarDrag(): AutoCloseable {
    val scrollbar = verticalScrollbarThumbDrawable as? SettingsScrollbarThumb ?: return AutoCloseable {}
    val drag = SettingsScrollbarDrag(this, scrollbar)
    val firstScroll = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
            if (dy != 0 && rv.scrollState == RecyclerView.SCROLL_STATE_DRAGGING) {
                scrollbar.userScrolled = true
            }
        }
    }
    scrollbar.userScrolled = false
    addOnScrollListener(firstScroll)
    addOnItemTouchListener(drag)
    return AutoCloseable {
        drag.finish()
        removeOnItemTouchListener(drag)
        removeOnScrollListener(firstScroll)
        scrollbar.userScrolled = false
    }
}

private class SettingsScrollbarDrag(
    private val list: RecyclerView,
    private val scrollbar: SettingsScrollbarThumb,
) : RecyclerView.SimpleOnItemTouchListener() {
    private val density = list.resources.displayMetrics.density
    private var pointerId = MotionEvent.INVALID_POINTER_ID
    private var grabFromTop = 0f
    private var trackTop = 0
    private var travel = 0
    private var wasFading = true

    override fun onInterceptTouchEvent(rv: RecyclerView, event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN || !event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)) {
            return false
        }
        if (!scrollbar.isThumbVisible()) return false
        val bounds = scrollbar.thumb.bounds
        val edgeSlop = 12 * density
        val verticalSlop = 4 * density
        if (event.x < bounds.left - edgeSlop || event.x > bounds.right + edgeSlop ||
            event.y < bounds.top - verticalSlop || event.y > bounds.bottom + verticalSlop) return false

        trackTop = list.paddingTop
        travel = list.height - trackTop - list.paddingBottom - bounds.height()
        if (travel <= 0 || !list.canScrollVertically(-1) && !list.canScrollVertically(1)) return false
        pointerId = event.getPointerId(0)
        grabFromTop = event.y - bounds.top
        wasFading = list.isScrollbarFadingEnabled
        if (wasFading) list.isScrollbarFadingEnabled = false
        list.invalidate()
        list.stopScroll()
        list.parent?.requestDisallowInterceptTouchEvent(true)
        return true
    }

    override fun onTouchEvent(rv: RecyclerView, event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointerId)
                if (index < 0) {
                    finish()
                    return
                }
                val progress = ((event.getY(index) - trackTop - grabFromTop) / travel).coerceIn(0f, 1f)
                val range = list.computeVerticalScrollRange()
                val maxOffset = range - list.computeVerticalScrollExtent()
                if (maxOffset > 0) {
                    // At the ends, allow RecyclerView to consume the full remaining distance.
                    val delta = when (progress) {
                        0f -> -range
                        1f -> range
                        else -> (maxOffset * progress).roundToInt() - list.computeVerticalScrollOffset()
                    }
                    if (delta != 0) list.scrollBy(0, delta)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == pointerId) finish()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> finish()
        }
    }

    fun finish() {
        if (pointerId == MotionEvent.INVALID_POINTER_ID) return
        pointerId = MotionEvent.INVALID_POINTER_ID
        if (wasFading) list.isScrollbarFadingEnabled = true
        list.invalidate()
        list.parent?.requestDisallowInterceptTouchEvent(false)
    }
}

/** Keeps SESL's optical horizontal edge and moves its native scroll progress into the list viewport. */
private class SettingsScrollbarThumb(private val list: RecyclerView, val thumb: Drawable) :
    DrawableWrapper(thumb) {
    // Preserve the measured thumb width for card alignment even before the first swipe.
    var userScrolled = false
    private var visibleUntil = 0L

    fun isThumbVisible(): Boolean =
        userScrolled && list.isVerticalScrollBarEnabled && !thumb.bounds.isEmpty && SystemClock.uptimeMillis() < visibleUntil

    override fun draw(canvas: Canvas) {
        if (!userScrolled) return
        val height = list.height
        val trackHeight = height - list.paddingTop - list.paddingBottom
        if (trackHeight <= 0) return
        val scale = trackHeight.toFloat() / height
        val original = bounds
        val top = list.paddingTop + (original.top * scale).roundToInt()
        val bottom = list.paddingTop + (original.bottom * scale).roundToInt()
        thumb.setBounds(original.left, top, original.right, bottom)
        // The platform stops drawing once a fade finishes, leaving the drawable's old bounds intact.
        val alpha = thumb.alpha
        val visibleFor = if (alpha == 255) maxOf(list.scrollBarDefaultDelayBeforeFade, 750).toLong()
            else list.scrollBarFadeDuration.toLong() * alpha / 255
        visibleUntil = SystemClock.uptimeMillis() + visibleFor
        thumb.draw(canvas)
    }
}
