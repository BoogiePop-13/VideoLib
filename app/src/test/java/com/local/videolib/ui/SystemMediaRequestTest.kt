package com.local.videolib.ui

import com.local.videolib.data.VideoItem
import org.junit.Assert.*
import org.junit.Test

class SystemMediaRequestTest {
    @Test fun `system confirmation respects 2000 URI limit and removes duplicates`() {
        val videos = (1L..2001L).map { VideoItem(it, "content://media/external_primary/video/media/$it", "$it.mp4", 1, 1, 1, "A", 1) }
        val request = SystemMediaRequest(SystemMediaAction.TRASH, videos + videos.first())
        assertEquals(listOf(2000, 1), request.batches.map { it.size })
        assertEquals(2001, request.batches.flatten().map { it.uriString }.toSet().size)
    }
}
