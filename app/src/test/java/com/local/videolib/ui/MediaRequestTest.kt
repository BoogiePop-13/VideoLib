package com.local.videolib.ui

import androidx.lifecycle.ViewModelStore
import com.local.videolib.data.VideoItem
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaRequestTest {
    private val rows = (1L..2001L).map {
        VideoItem(it, "content://media/external_primary/video/media/$it", "$it.mp4", 1000, 25, 9, "Trips", it)
    }

    @Test fun cancellingTheSecondWriteGrantDoesNotClaimThatFilesWereMoved() {
        val store = ViewModelStore()
        try {
            val manager = MediaManagementViewModel(RuntimeEnvironment.getApplication())
            store.put("request", manager)
            var writes = 0
            manager.request(SystemMediaAction.WRITE, rows) { writes++ }
            assertEquals(listOf(2000, 1), manager.systemRequest!!.batches.map { it.size })
            manager.systemResult(true)
            assertEquals(0, writes)
            manager.systemResult(false)
            assertEquals(0, writes)
            assertNull(manager.systemRequest)
            assertTrue(manager.message.orEmpty().contains("未更改"))
        } finally { store.clear() }
    }

    @Test fun repeatedUrisAreDeduplicatedButOtherVolumesAreRetained() {
        val first = rows.first()
        val other = first.copy(volumeName = "card", uriString = "content://media/card/video/media/1")
        val request = SystemMediaRequest(SystemMediaAction.TRASH, listOf(first, first, other))
        assertEquals(listOf(first, other), request.batches.single())
    }
}
