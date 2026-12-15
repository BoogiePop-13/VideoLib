package com.local.videolib.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.PixelCopy
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import androidx.appcompat.app.AlertDialog
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import kotlin.math.roundToInt

internal fun AlertDialog.useOneUiDialogGlass(bottomInsetPx: Int? = null) {
    seslSetBackgroundBlurEnabled(false)
    val dialogWindow = window ?: return
    val hostWindow = context.hostActivity()?.window ?: return
    if (hostWindow === dialogWindow) return
    val themedBackground = context.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground)).use {
        it.getDrawable(0)?.mutate()
    } ?: return
    // Keep the native shape and device-dependent side padding. Only align the bottom with the edit pill.
    val nativeBackground = if (bottomInsetPx == null) themedBackground else {
        val padding = Rect().also { themedBackground.getPadding(it) }
        val content = (themedBackground as? InsetDrawable)?.drawable ?: themedBackground
        val inner = Rect().also { content.getPadding(it) }
        InsetDrawable(content, padding.left - inner.left, padding.top - inner.top,
            padding.right - inner.right, bottomInsetPx - inner.bottom)
    }
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val veil = ColorUtils.setAlphaComponent(
        if (night) context.nativeDialogDarkColor() else Color.WHITE,
        (LibraryPillBackgroundColor.alpha * 255).roundToInt(),
    )
    val radiusPx = LibraryPillHazeStyle.blurRadius.value * context.resources.displayMetrics.density
    val surface = OneUiDialogGlassDrawable(nativeBackground, veil, radiusPx)
    dialogWindow.setBackgroundDrawable(surface)
    DialogGlassCapture(hostWindow, dialogWindow.decorView, surface, radiusPx.roundToInt()).bind()
}

private fun Context.nativeDialogDarkColor(): Int {
    val value = TypedValue()
    val hasColor = theme.resolveAttribute(android.R.attr.colorBackground, value, true) &&
        value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT
    return if (hasColor) value.data else Color.DKGRAY
}

private tailrec fun Context.hostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.hostActivity()
    else -> null
}

private class DialogGlassCapture(
    private val hostWindow: Window,
    private val dialog: View,
    private val surface: OneUiDialogGlassDrawable,
    private val sampleMargin: Int,
) : View.OnAttachStateChangeListener, ViewTreeObserver.OnDrawListener {
    private val host = hostWindow.decorView
    private val mainHandler = Handler(Looper.getMainLooper())
    private val capture = Runnable(::captureHostWindow)
    private var hostObserver: ViewTreeObserver? = null
    private var inFlight = false
    private var dirty = false
    private var retry = true
    private var hasFrame = false
    private var attachment = 0

    fun bind() {
        dialog.addOnAttachStateChangeListener(this)
        dialog.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> scheduleCapture() }
        if (dialog.isAttachedToWindow) onViewAttachedToWindow(dialog)
    }

    override fun onViewAttachedToWindow(view: View) {
        retry = true
        hostObserver = host.viewTreeObserver.also { it.addOnDrawListener(this) }
        scheduleCapture()
    }

    override fun onViewDetachedFromWindow(view: View) {
        attachment++
        dirty = false
        hasFrame = false
        mainHandler.removeCallbacks(capture)
        hostObserver?.takeIf { it.isAlive }?.removeOnDrawListener(this)
        hostObserver = null
        surface.clearFrame()
    }

    override fun onDraw() = scheduleCapture()

    private fun scheduleCapture() {
        if (!dialog.isAttachedToWindow) return
        if (inFlight) {
            dirty = true
            return
        }
        if (!mainHandler.hasCallbacks(capture)) mainHandler.postDelayed(capture, if (hasFrame || !retry) 32L else 0L)
    }

    private fun captureHostWindow() {
        if (!dialog.isAttachedToWindow || !host.isAttachedToWindow || !dialog.isHardwareAccelerated ||
            dialog.width <= 0 || dialog.height <= 0
        ) return
        val dialogOrigin = IntArray(2).also { dialog.getLocationOnScreen(it) }
        val hostOrigin = IntArray(2).also { host.getLocationOnScreen(it) }
        val left = dialogOrigin[0] - hostOrigin[0]
        val top = dialogOrigin[1] - hostOrigin[1]
        val sample = Rect(left - sampleMargin, top - sampleMargin, left + dialog.width + sampleMargin, top + dialog.height + sampleMargin)
        if (!sample.intersect(0, 0, host.width, host.height)) return
        val bitmap = createBitmap((sample.width() + 1) / 2, (sample.height() + 1) / 2)
        val thisAttachment = attachment
        inFlight = true
        dirty = false
        try {
            // The host surface contains this app's content before the dialog or its dim layer is composed.
            PixelCopy.request(hostWindow, Rect(sample), bitmap, { result ->
                inFlight = false
                if (result == PixelCopy.SUCCESS && thisAttachment == attachment && dialog.isAttachedToWindow) {
                    surface.setFrame(bitmap, sample, left, top)
                    hasFrame = true
                } else {
                    bitmap.recycle()
                    if (result == PixelCopy.ERROR_SOURCE_NO_DATA && retry && thisAttachment == attachment) {
                        retry = false
                        dirty = true
                    }
                }
                if (dirty) scheduleCapture()
            }, mainHandler)
        } catch (_: IllegalArgumentException) {
            inFlight = false
            bitmap.recycle()
        }
    }
}

private class OneUiDialogGlassDrawable(
    private val nativeBackground: Drawable,
    veilColor: Int,
    radiusPx: Float,
) : Drawable() {
    private val blur by lazy(LazyThreadSafetyMode.NONE) {
        RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
    }
    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val veil = Paint().apply { color = veilColor }
    private val mask = Paint().apply { blendMode = BlendMode.DST_IN }
    private val drawingBounds = RectF()
    private var frame: RenderNode? = null

    fun setFrame(bitmap: Bitmap, sample: Rect, left: Int, top: Int) {
        val renderNode = frame ?: RenderNode("OneUiDialogGlass").also { it.setRenderEffect(blur) }
        renderNode.setPosition(sample.left - left, sample.top - top, sample.right - left, sample.bottom - top)
        renderNode.beginRecording().drawBitmap(bitmap, null, Rect(0, 0, sample.width(), sample.height()), imagePaint)
        renderNode.endRecording()
        frame = renderNode
        invalidateSelf()
    }

    fun clearFrame() {
        frame?.discardDisplayList()
        frame = null
    }

    override fun draw(canvas: Canvas) {
        val snapshot = frame
        if (snapshot == null || !canvas.isHardwareAccelerated) {
            nativeBackground.draw(canvas)
            return
        }
        val layer = canvas.saveLayer(drawingBounds, null)
        canvas.withTranslation(drawingBounds.left, drawingBounds.top) { drawRenderNode(snapshot) }
        canvas.drawRect(drawingBounds, veil)
        val clipping = canvas.saveLayer(drawingBounds, mask)
        nativeBackground.draw(canvas)
        canvas.restoreToCount(clipping)
        canvas.restoreToCount(layer)
    }

    override fun onBoundsChange(bounds: Rect) {
        nativeBackground.bounds = bounds
        drawingBounds.set(bounds)
        clearFrame()
    }

    override fun getPadding(padding: Rect): Boolean = nativeBackground.getPadding(padding)

    override fun getOutline(outline: Outline) = nativeBackground.getOutline(outline)

    override fun getMinimumWidth(): Int = nativeBackground.minimumWidth

    override fun getMinimumHeight(): Int = nativeBackground.minimumHeight

    override fun setAlpha(alpha: Int) {
        nativeBackground.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        nativeBackground.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Android")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
