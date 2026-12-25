package com.local.videolib.ui.settings

import android.animation.ValueAnimator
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
import com.local.videolib.R
import com.local.videolib.ui.components.ScrollbarGrip
import com.local.videolib.ui.components.ScrollbarGripFeedback
import com.local.videolib.ui.components.ScrollbarIdleDelayMillis
import com.local.videolib.ui.components.fixedScrollbarThumbLength
import com.local.videolib.ui.components.scrollbarDragFraction
import kotlin.math.roundToInt

/** Measures the painted thumb once per binding so card edges follow its visible contour. */
internal fun RecyclerView.applySettingsScrollbarStyle(accentColor: Int): Int {
    val current = verticalScrollbarThumbDrawable ?: return 0
    val scrollbar = current as? SettingsScrollbarThumb ?: SettingsScrollbarThumb(this, current.mutate())
    val thumb = scrollbar.thumb
    thumb.setTint(accentColor)
    scrollbar.accentColor = accentColor
    if (current !== scrollbar) verticalScrollbarThumbDrawable = scrollbar
    isScrollbarFadingEnabled = true
    scrollBarDefaultDelayBeforeFade = ScrollbarIdleDelayMillis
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
    return if (isScrollbarOnLeft()) {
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
        scrollbar.clearGrip()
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
        val bounds = scrollbar.logicalBounds
        val edgeSlop = 12 * density
        val verticalSlop = 6 * density
        if (event.x < bounds.left - edgeSlop || event.x > bounds.right + edgeSlop ||
            event.y < bounds.top - verticalSlop || event.y > bounds.bottom + verticalSlop) return false

        val trackHeight = list.height - list.paddingTop - list.paddingBottom
        if (trackHeight <= bounds.height() || !list.canScrollVertically(-1) && !list.canScrollVertically(1)) return false
        pointerId = event.getPointerId(0)
        trackTop = list.paddingTop
        travel = trackHeight - bounds.height()
        grabFromTop = event.y - bounds.top
        wasFading = list.isScrollbarFadingEnabled
        if (wasFading) list.isScrollbarFadingEnabled = false
        list.invalidate()
        list.stopScroll()
        list.parent?.requestDisallowInterceptTouchEvent(true)
        scrollbar.setGrabbed(true)
        list.performHapticFeedback(ScrollbarGripFeedback)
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
        scrollbar.setGrabbed(false)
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
    private val lengthPx = list.resources.getDimension(R.dimen.settings_scrollbar_thumb_length)
    private val activeThumb = ScrollbarGrip(list.resources)
    var accentColor: Int = Color.TRANSPARENT
    val logicalBounds = Rect()
    private var grip = 0f
    private var gripAnimator: ValueAnimator? = null

    fun setGrabbed(grabbed: Boolean) {
        gripAnimator?.cancel()
        gripAnimator = ValueAnimator.ofFloat(grip, if (grabbed) 1f else 0f).apply {
            duration = 120L
            addUpdateListener {
                grip = it.animatedValue as Float
                list.invalidate()
            }
            start()
        }
    }

    fun clearGrip() {
        gripAnimator?.cancel()
        gripAnimator = null
        grip = 0f
    }

    fun isThumbVisible(): Boolean =
        userScrolled && list.isVerticalScrollBarEnabled && !logicalBounds.isEmpty && SystemClock.uptimeMillis() < visibleUntil

    override fun draw(canvas: Canvas) {
        if (!userScrolled) return
        val height = list.height
        val trackHeight = height - list.paddingTop - list.paddingBottom
        val original = bounds
        val length = fixedScrollbarThumbLength(trackHeight.toFloat(), lengthPx).roundToInt()
        if (length <= 0) return
        val progress = scrollbarDragFraction(original.top.toFloat(), (height - original.height()).toFloat(), 0f)
        val top = list.paddingTop + (progress * (trackHeight - length)).roundToInt()
        logicalBounds.set(original.left, top, original.right, top + length)
        // The platform stops drawing once a fade finishes, leaving the drawable's old bounds intact.
        val alpha = thumb.alpha
        val visibleFor = if (alpha == 255) maxOf(list.scrollBarDefaultDelayBeforeFade, 750).toLong()
            else list.scrollBarFadeDuration.toLong() * alpha / 255
        visibleUntil = SystemClock.uptimeMillis() + visibleFor
        if (grip > 0f) {
            activeThumb.draw(canvas, logicalBounds, grip, accentColor, alpha)
        } else {
            thumb.bounds = logicalBounds
            thumb.draw(canvas)
        }
    }
}

private fun RecyclerView.isScrollbarOnLeft(): Boolean =
    verticalScrollbarPosition == View.SCROLLBAR_POSITION_LEFT ||
        (verticalScrollbarPosition == View.SCROLLBAR_POSITION_DEFAULT && layoutDirection == View.LAYOUT_DIRECTION_RTL)
