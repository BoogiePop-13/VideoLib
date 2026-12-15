package com.local.videolib.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoEditingTest {
    private val first = VideoItem(1L, "content://media/external/video/media/1", "first.mp4", 10000L, 100L, 1L, "Camera", 1L)
    private val second = first.copy(id = 2L, uriString = "content://media/external/video/media/2", name = "second.mp4")

    @Test fun `single selection opens the selected video instead of the first item`() {
        assertEquals(second, singleVideoForEditing(listOf(first, second), setOf(second.uriString)))
    }

    @Test fun `empty selection has no editing target`() {
        assertNull(singleVideoForEditing(listOf(first, second), emptySet()))
    }

    @Test fun `multiple selected videos are never silently reduced to one`() {
        assertNull(singleVideoForEditing(listOf(first, second), setOf(first.uriString, second.uriString)))
        assertNull(singleVideoForEditing(listOf(first), setOf(first.uriString, second.uriString)))
    }

    @Test fun `removed or out of scope selection cannot open a different video`() {
        assertNull(singleVideoForEditing(listOf(first), setOf(second.uriString)))
        assertNull(singleVideoForEditing(emptyList(), setOf(first.uriString)))
    }
}
