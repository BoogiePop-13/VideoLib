package com.local.videolib.ui

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.local.videolib.ui.components.AbovePillMenuPositionProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class AbovePillMenuPositionProviderTest {
    private val provider = AbovePillMenuPositionProvider(gap = 45, margin = 30)

    @Test fun heightLimitKeepsShortMenusClearOfTheStatusBarAndTheWholePill() {
        val compact = AbovePillMenuPositionProvider(gap = 12, margin = 8)
        assertEquals(126, compact.availableHeight(anchorTop = 162, safeTop = 24))
        assertEquals(142, compact.availableHeight(anchorTop = 162, safeTop = 0))
        assertEquals(0, compact.availableHeight(anchorTop = 30, safeTop = 24))
    }

    @Test fun `phone menu leaves 12dp above the entire pill`() {
        val anchor = IntRect(83, 2728, 1358, 2998)
        val popup = IntSize(420, 555)
        val position = provider.calculatePosition(anchor, IntSize(1440, 3120), LayoutDirection.Ltr, popup)
        assertEquals(45, anchor.top - (position.y + popup.height))
        assertEquals(anchor.right, position.x + popup.width)
    }

    @Test fun `narrow screen keeps menu inside horizontal margins`() {
        val position = AbovePillMenuPositionProvider(gap = 12, margin = 8)
            .calculatePosition(IntRect(0, 600, 320, 672), IntSize(320, 720), LayoutDirection.Ltr, IntSize(280, 148))
        assertEquals(32, position.x)
        assertEquals(440, position.y)
    }

    @Test fun `rtl aligns to the start edge of the pill`() {
        val position = provider.calculatePosition(IntRect(83, 2728, 1358, 2998), IntSize(1440, 3120), LayoutDirection.Rtl, IntSize(420, 390))
        assertEquals(83, position.x)
        assertEquals(2293, position.y)
    }

    @Test fun `top and left edges stay within the window`() {
        val position = provider.calculatePosition(IntRect(-10, 100, 110, 172), IntSize(320, 720), LayoutDirection.Ltr, IntSize(200, 148))
        assertEquals(30, position.x)
        assertEquals(30, position.y)
    }

    @Test fun shadowPaddingPreservesThePanelAlignmentAndStopsAtThePill() {
        val padded = AbovePillMenuPositionProvider(gap = 12, margin = 8, shadowPadding = 20)
        val anchor = IntRect(80, 600, 360, 672)
        val window = IntSize(412, 720)
        val popup = IntSize(195, 212)
        val ltr = padded.calculatePosition(anchor, window, LayoutDirection.Ltr, popup)
        val rtl = padded.calculatePosition(anchor, window, LayoutDirection.Rtl, popup)

        assertEquals(anchor.right, ltr.x + popup.width - 20)
        assertEquals(anchor.left, rtl.x + 20)
        assertEquals(12, anchor.top - (ltr.y + popup.height - 12))
        assertEquals(anchor.top, ltr.y + popup.height)
        assertEquals(130, padded.availableHeight(anchorTop = 162, safeTop = 0))
    }
}
