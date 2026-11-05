package com.local.videolib.player

import org.junit.Assert.*
import org.junit.Test

class PreviewFrameCacheTest {
    @Test fun `scrubbing groups nearby positions into one second frames`() {
        assertEquals(1000L, previewBucket(1234))
        assertEquals(1000L, previewBucket(1999))
        assertEquals(0L, previewBucket(-1000))
        assertTrue(previewBucket(Long.MAX_VALUE) > 0)
    }
    @Test fun `frame cache keeps recently reused frames with bounded memory`() {
        val cache = PreviewFrameCache<String>(2)
        cache.put(0, "start"); cache.put(1000, "one")
        assertEquals("start", cache[0])
        cache.put(2000, "two")
        assertNull(cache[1000])
        assertEquals("start", cache[0])
        assertEquals("two", cache[2000])
    }
}
