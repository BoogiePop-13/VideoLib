package com.local.videolib.ui.settings

import androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_BOTTOM_LEFT
import androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_BOTTOM_RIGHT
import androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_NONE
import androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_TOP_LEFT
import androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_TOP_RIGHT

internal object SettingsGlassGeometry {
    fun viewportExtent(parentExtent: Int, startInset: Int, endInset: Int): Int =
        parentExtent + startInset + endInset

    fun edgeExtent(systemBarInset: Int, feather: Int): Int =
        if (systemBarInset > 0) systemBarInset + feather else 0

    fun collapseProgress(offset: Int, scrollRange: Int): Float =
        if (scrollRange > 0) (-offset.toFloat() / scrollRange).coerceIn(0f, 1f) else 1f

    fun headerOverlapProgress(headerTop: Float, headerBottom: Float, contentTop: Float): Float {
        val height = headerBottom - headerTop
        return if (height > 0f) ((headerBottom - contentTop) / height).coerceIn(0f, 1f) else 0f
    }

    fun alignedBackTranslation(currentTranslation: Float, buttonLeft: Int, cardLeft: Int): Float =
        currentTranslation + cardLeft - buttonLeft

    fun sectionRowCorners(index: Int, count: Int): Int {
        val top = if (index == 0) ROUNDED_CORNER_TOP_LEFT or ROUNDED_CORNER_TOP_RIGHT else ROUNDED_CORNER_NONE
        val bottom = if (index == count - 1) ROUNDED_CORNER_BOTTOM_LEFT or ROUNDED_CORNER_BOTTOM_RIGHT else ROUNDED_CORNER_NONE
        return top or bottom
    }
}
