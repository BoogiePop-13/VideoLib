package com.local.videolib.player

import org.junit.Assert.*
import org.junit.Test

class PlayerLevelsTest {
    @Test fun brightnessUsesWindowThenSystemThenFallback() {
        assertEquals(0.85f, initialBrightness(0.85f, 10), 0.001f)
        assertEquals(20f / 255, initialBrightness(-1f, 20), 0.001f)
        assertEquals(1f, initialBrightness(-1f, 255), 0.001f)
        assertEquals(0.5f, initialBrightness(-1f, null), 0.001f)
    }

    @Test fun repeatedPointerSamplesChangeTheSystemVolumeOnlyOnNewSteps() {
        val changes = mutableListOf<Int>()
        val drag = VolumeDrag(5, 10)
        for (fraction in listOf(0f, 0.01f, 0.1f, 0.11f, 1f, 1f, -1f, -1f)) {
            drag.update(fraction) { changes.add(it) }
        }
        assertEquals(listOf(6, 10, 0), changes)
    }

    @Test fun prefetchOnlyWarmsAdjacentSecondsUntilAnActualSeek() {
        val twoHours = 7200000L
        assertEquals(listOf(0L, 1000L), nearbyPreviewPositions(twoHours, 0))
        assertEquals(listOf(157000L, 156000L, 158000L), nearbyPreviewPositions(twoHours, 157000))
        assertEquals(listOf(0L), nearbyPreviewPositions(300, 120))
        assertTrue(nearbyPreviewPositions(0, 0).isEmpty())
        assertTrue(nearbyPreviewPositions(twoHours, twoHours).all { it in 0 until twoHours })
        assertTrue(previewWarmPositions(twoHours, 0).size > 10)
    }
}
