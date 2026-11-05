package com.local.videolib.player

import org.junit.Assert.*
import org.junit.Test

class TimelineTicksTest {
    @Test fun `ticks exclude invalid times and unknown duration`() {
        val chapters = listOf(VideoChapter(0, "开始"), VideoChapter(50_000, "中间"), VideoChapter(120_000, "越界"))
        val marks = listOf(VideoBookmark("a", 75_000, "重点"))
        assertTrue(timelineTicks(chapters, marks, 0).isEmpty())
        val ticks = timelineTicks(chapters, marks, 100_000)
        assertEquals(listOf(0f, 0.5f, 0.75f), ticks.map { it.fraction })
        assertTrue(ticks.last().bookmark)
    }
    @Test fun `crowded markers share a pixel bin and bookmark takes priority`() {
        val ticks = (0..1000).map { TimelineTick(it / 1000f, false) } + TimelineTick(0.501f, true)
        val compact = compactTimelineTicks(ticks, 100f)
        assertTrue(compact.size <= 35)
        assertTrue(compact.any { it.bookmark && it.fraction == 0.501f })
        assertTrue(compactTimelineTicks(ticks, 0f).isEmpty())
    }
}
