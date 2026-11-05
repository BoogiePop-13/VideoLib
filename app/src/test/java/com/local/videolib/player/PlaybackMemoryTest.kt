package com.local.videolib.player

import org.junit.Assert.*
import org.junit.Test

class PlaybackMemoryTest {
    @Test fun `preferences reject corrupted speed and resize values`() {
        assertEquals(PlaybackPreference(), PlaybackPreference(Float.NaN, 9).validated())
        assertEquals(PlaybackPreference(1.25f, 4), PlaybackPreference(1.25f, 4).validated())
        assertEquals(PlaybackPreference(1.5f, 3), PlaybackPreference(1.5f, 3).validated())
        assertEquals(0, PlaybackPreference(resizeMode = 1).validated().resizeMode)
    }

    @Test fun `bookmark roundtrip preserves unicode tabs and newlines`() {
        val marks = listOf(VideoBookmark("id", 42_000, "重点\t人物\n出场 🎬"))
        assertEquals(marks, decodeBookmarks(encodeBookmarks(marks)))
    }

    @Test fun `broken bookmark row does not erase other marks`() {
        val good = VideoBookmark("good", 10_000, "开始")
        assertEquals(listOf(good), decodeBookmarks("bad row\n" + encodeBookmarks(listOf(good)) + "\nx\t-1\tYQ=="))
    }

    @Test fun `same second reuses mark and out of duration entries are hidden`() {
        val existing = VideoBookmark("a", 12_300, "重点")
        assertEquals(listOf(existing), addBookmark(listOf(existing), 12_900, "b"))
        val marks = addBookmark(listOf(existing), 5_000, "b")
        assertEquals(listOf(5_000L, 12_300L), marks.map { it.positionMs })
        assertEquals(listOf(marks.first()), visibleBookmarks(marks, 10_000))
        assertEquals(marks, visibleBookmarks(marks, 0))
    }
}
