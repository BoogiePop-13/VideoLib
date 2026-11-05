package com.local.videolib.data

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class TransferBatchTest {
    private fun entry(id: Long) = TransferEntry(VideoItem(id, "content://media/external_primary/video/media/$id", "$id.mp4", 1000, 100, 1, "A", 1), "external_primary", "Movies/B/")

    @Test fun `retry excludes successful files and keeps failed entries`() = runBlocking {
        val batch = TransferBatch(listOf(entry(1), entry(2), entry(3)), copy = true)
        val result = batch.run { e, progress, committed ->
            progress(50)
            if (e.video.id == 2L) throw IOException("disk full")
            progress(100); committed()
        }
        assertEquals(listOf(1L,3L), result.completed.map { it.video.id })
        assertEquals(listOf(2L), result.retryEntries.map { it.video.id })
        assertFalse(result.cancelled)
        assertEquals(2, batch.progress.value.completedCount)
    }

    @Test fun `cancellation after commit never schedules the committed file again`() = runBlocking {
        val batch = TransferBatch(listOf(entry(1),entry(2)), copy = true)
        val result = batch.run { _, _, committed -> committed(); throw CancellationException("cancel after publication") }
        assertTrue(result.cancelled)
        assertEquals(listOf(1L),result.completed.map { it.video.id })
        assertEquals(listOf(2L),result.retryEntries.map { it.video.id })
        assertTrue(result.failures.isEmpty())
    }

    @Test fun `current file byte progress is included before commit`() = runBlocking {
        val batch = TransferBatch(listOf(entry(1),entry(2)), copy = true)
        batch.run { e, progress, committed ->
            progress(50)
            assertEquals(if(e.video.id==1L)50L else 150L,batch.progress.value.bytesProcessed)
            committed()
        }
        assertEquals(200L,batch.progress.value.bytesProcessed)
        assertEquals(1f,batch.progress.value.fraction)
    }
}
