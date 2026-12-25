package com.local.videolib.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider

/** Places the menu above the complete edit pill instead of falling back to the window bottom. */
internal class AbovePillMenuPositionProvider(
    private val gap: Int,
    private val margin: Int,
    private val shadowPadding: Int = 0,
) : PopupPositionProvider {
    private val windowMargin = (margin - shadowPadding).coerceAtLeast(0)
    private val bottomShadowPadding = minOf(shadowPadding, gap)

    fun availableHeight(anchorTop: Int, safeTop: Int): Int =
        (anchorTop - gap - maxOf(safeTop, margin, shadowPadding)).coerceAtLeast(0)

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val alignedX = if (layoutDirection == LayoutDirection.Ltr) {
            anchorBounds.right - popupContentSize.width + shadowPadding
        } else {
            anchorBounds.left - shadowPadding
        }
        return IntOffset(
            x = alignedX.coerceIn(
                windowMargin,
                (windowSize.width - popupContentSize.width - windowMargin).coerceAtLeast(windowMargin),
            ),
            y = (anchorBounds.top - popupContentSize.height - gap + bottomShadowPadding).coerceAtLeast(windowMargin),
        )
    }
}
