package com.local.videolib.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

internal fun pillMenuTarget(source: IntRect, window: IntSize, menu: IntSize, above: Boolean,
    margin: Int, topInset: Int, bottomInset: Int, direction: LayoutDirection): IntRect {
    val x = (if (direction == LayoutDirection.Ltr) source.right - menu.width else source.left)
        .coerceIn(margin, (window.width - menu.width - margin).coerceAtLeast(margin))
    val minY = maxOf(margin, topInset)
    val maxY = (window.height - maxOf(margin, bottomInset) - menu.height).coerceAtLeast(minY)
    val y = (if (above) source.bottom - menu.height else source.top).coerceIn(minY, maxY)
    return IntRect(x, y, x + menu.width, y + menu.height)
}

internal fun pillMenuFrame(source: Rect, target: Rect, progress: Float): Rect {
    val p = progress.coerceIn(0f, 1f)
    return Rect(source.left + (target.left - source.left) * p, source.top + (target.top - source.top) * p,
        source.right + (target.right - source.right) * p, source.bottom + (target.bottom - source.bottom) * p)
}
