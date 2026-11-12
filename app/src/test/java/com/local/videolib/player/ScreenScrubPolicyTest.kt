package com.local.videolib.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenScrubPolicyTest {
    @Test fun `small swipe in a two hour video advances seconds rather than minutes`() {
        assertEquals(3_606_000L, screenScrubPosition(3_600_000L, 50f, 1000f, 7_200_000L, fineScrubbing = true))
        assertEquals(3_594_000L, screenScrubPosition(3_600_000L, -50f, 1000f, 7_200_000L, fineScrubbing = true))
    }

    @Test fun `short video uses its own duration and a whole screen spans at most two minutes`() {
        assertEquals(1_250L, screenScrubPosition(0, 250f, 1000f, 5_000, fineScrubbing = true))
        assertEquals(120_000L, screenScrubPosition(0, 1000f, 1000f, 7_200_000, fineScrubbing = true))
    }

    @Test fun `standard mode is the default and restores the original swipe sensitivity`() {
        assertEquals(4_032_000L, screenScrubPosition(3_600_000L, 50f, 1000f, 7_200_000L))
        assertEquals(3_168_000L, screenScrubPosition(3_600_000L, -50f, 1000f, 7_200_000L))
        assertEquals(18_000L, screenScrubPosition(0, 250f, 1000f, 60_000L))
    }

    @Test fun `the same gesture follows the newly selected mode without changing the start position`() {
        assertEquals(120_000L, screenScrubPosition(60_000, 500f, 1000f, 3_600_000, fineScrubbing = true))
        assertEquals(2_220_000L, screenScrubPosition(60_000, 500f, 1000f, 3_600_000, fineScrubbing = false))
    }

    @Test fun `swiping clamps to the video boundaries`() {
        for (fine in listOf(false, true)) {
            assertEquals(0L, screenScrubPosition(1000, -1000f, 1000f, 7_200_000, fine))
            assertEquals(7_200_000L, screenScrubPosition(7_199_000, 1000f, 1000f, 7_200_000, fine))
        }
    }

    @Test fun `invalid geometry does not move the playhead`() {
        for (fine in listOf(false, true)) {
            assertEquals(500L, screenScrubPosition(500, 100f, 0f, 5000, fine))
            assertEquals(500L, screenScrubPosition(500, Float.NaN, 1000f, 5000, fine))
            assertEquals(0L, screenScrubPosition(500, 100f, 1000f, 0, fine))
        }
    }

    @Test fun `large durations cannot overflow at the end of a video`() {
        for (fine in listOf(false, true)) {
            assertEquals(Long.MAX_VALUE, screenScrubPosition(Long.MAX_VALUE - 1, Float.MAX_VALUE, 1f, Long.MAX_VALUE, fine))
            assertEquals(0L, screenScrubPosition(1, -Float.MAX_VALUE, 1f, Long.MAX_VALUE, fine))
        }
    }
}
