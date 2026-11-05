package com.local.videolib.data

import org.junit.Assert.*
import org.junit.Test

class VideoDetailsTest {
    @Test fun `frame rate uses playback track value or frame count and duration`() {
        assertEquals(29.97, playbackFrameRate(29.97, 240L, 10_000L)!!, 0.001)
        assertEquals(24.0, playbackFrameRate(null, 240L, 10_000L)!!, 0.001)
        assertNull(playbackFrameRate(Double.NaN, 0L, 0L))
        assertNull(playbackFrameRate(-1.0, null, 1000L))
    }

    @Test fun `full path falls back to source when location is unknown or invalid`() {
        assertEquals("/storage/emulated/0/Movies/VideoLib/a.mp4", mediaDetailPath("/storage/emulated/0", "Movies/VideoLib/", "a.mp4", "content://a"))
        assertEquals("content://a", mediaDetailPath(null, "Movies/", "a.mp4", "content://a"))
        assertEquals("content://a", mediaDetailPath("/storage/emulated/0", "../Movies/", "a.mp4", "content://a"))
        assertEquals("content://a", mediaDetailPath("/storage/emulated/0", "Movies/", "../a.mp4", "content://a"))
    }
}
