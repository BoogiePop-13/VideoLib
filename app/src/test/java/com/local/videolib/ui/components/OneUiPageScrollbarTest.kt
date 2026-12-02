package com.local.videolib.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OneUiPageScrollbarTest {
    @Test fun unknownMetricsHaveNoThumb() {
        assertNull(calculateScrollbarThumb(Int.MAX_VALUE, 2000, 800, 600f, 48f))
        assertNull(calculateScrollbarThumb(0, Int.MAX_VALUE, 800, 600f, 48f))
        assertNull(calculateScrollbarThumb(0, 2000, Int.MAX_VALUE, 600f, 48f))
    }

    @Test fun emptyAndShortPagesHaveNoThumb() {
        assertNull(calculateScrollbarThumb(0, 0, 800, 600f, 48f))
        assertNull(calculateScrollbarThumb(0, 800, 800, 600f, 48f))
        assertNull(calculateScrollbarThumb(0, 400, 800, 600f, 48f))
        assertNull(calculateScrollbarThumb(0, 2000, 0, 600f, 48f))
        assertNull(calculateScrollbarThumb(0, 2000, 800, 0f, 48f))
    }

    @Test fun thumbSizeAndPositionFollowTheVisibleFraction() {
        assertEquals(ScrollbarThumb(0f, 240f), calculateScrollbarThumb(0, 2000, 800, 600f, 48f))
        assertEquals(ScrollbarThumb(180f, 240f), calculateScrollbarThumb(600, 2000, 800, 600f, 48f))
        assertEquals(ScrollbarThumb(360f, 240f), calculateScrollbarThumb(1200, 2000, 800, 600f, 48f))
    }

    @Test fun veryLongLibrariesKeepTheThumbVisibleAndInsideTheTrack() {
        assertEquals(ScrollbarThumb(552f, 48f), calculateScrollbarThumb(9999200, 10000000, 800, 600f, 48f))
        assertEquals(ScrollbarThumb(0f, 20f), calculateScrollbarThumb(0, 10000000, 800, 20f, 48f))
    }

    @Test fun estimatedOffsetsAreClampedAtBothEnds() {
        assertEquals(ScrollbarThumb(0f, 240f), calculateScrollbarThumb(-20, 2000, 800, 600f, 48f))
        assertEquals(ScrollbarThumb(360f, 240f), calculateScrollbarThumb(1500, 2000, 800, 600f, 48f))
    }
}
