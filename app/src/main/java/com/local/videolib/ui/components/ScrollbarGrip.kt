package com.local.videolib.ui.components

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.HapticFeedbackConstants
import com.local.videolib.R

internal const val ScrollbarIdleDelayMillis = 900
internal const val ScrollbarGripFeedback = HapticFeedbackConstants.CLOCK_TICK

/** Draw the active capsule directly so transparent nine-patch margins do not eat its growth. */
internal class ScrollbarGrip(resources: Resources) {
    val endOutset = resources.getDimensionPixelSize(R.dimen.settings_scrollbar_grab_outset)
    private val idleWidth = 4f * resources.displayMetrics.density
    private val activeWidth = resources.getDimension(R.dimen.settings_scrollbar_grab_width)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(canvas: Canvas, bounds: Rect, progress: Float, accent: Int, alpha: Int) {
        val halfWidth = (idleWidth + (activeWidth - idleWidth) * progress) / 2f
        val outset = endOutset * progress
        val center = bounds.exactCenterX()
        paint.color = accent
        paint.alpha = alpha
        canvas.drawRoundRect(
            center - halfWidth, bounds.top - outset, center + halfWidth, bounds.bottom + outset,
            halfWidth, halfWidth, paint,
        )
    }
}
