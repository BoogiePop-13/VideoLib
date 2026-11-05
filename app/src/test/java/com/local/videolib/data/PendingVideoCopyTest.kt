package com.local.videolib.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Test

class PendingVideoCopyTest {
    @Test fun `copy reports byte progress and commits once after publication`() = runBlocking {
        val bytes = ByteArray(600_000) { (it % 127).toByte() }
        val progress = mutableListOf<Long>()
        val events = mutableListOf<String>()
        copyPendingVideo(bytes.size.toLong(), { ByteArrayInputStream(bytes) }, { ByteArrayOutputStream() },
            { events += "publish" }, { events += "discard" },
            onProgress = { progress += it }, onCommitted = { events += "commit" })
        assertEquals(listOf("publish", "commit"), events)
        assertEquals(bytes.size.toLong(), progress.last())
        assertTrue(progress.zipWithNext().all { (a,b) -> b > a })
        assertTrue(progress.size >= 3)
    }

    @Test fun `cancelling between chunks discards pending copy without committing`() = runBlocking {
        var discarded = false
        var published = false
        var committed = false
        val task = launch {
            copyPendingVideo(600_000, { ByteArrayInputStream(ByteArray(600_000)) }, { ByteArrayOutputStream() },
                { published = true }, { discarded = true },
                onProgress = { coroutineContext[kotlinx.coroutines.Job]!!.cancel() }, onCommitted = { committed = true })
        }
        task.join()
        assertTrue(task.isCancelled)
        assertTrue(discarded)
        assertFalse(published)
        assertFalse(committed)
    }

    @Test fun `complete copy publishes all bytes and keeps source unchanged`() = runBlocking {
        val source = byteArrayOf(1, 2, 3, 4)
        val output = ByteArrayOutputStream()
        var published = false
        var discarded = false
        copyPendingVideo(4, { ByteArrayInputStream(source) }, { output }, { published = true }, { discarded = true })
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), source)
        assertArrayEquals(source, output.toByteArray())
        assertTrue(published)
        assertFalse(discarded)
    }

    @Test fun `short read never publishes and discards incomplete row`() = runBlocking {
        var published = false
        var discarded = false
        val result = runCatching {
            copyPendingVideo(10, { ByteArrayInputStream(byteArrayOf(1)) }, { ByteArrayOutputStream() }, { published = true }, { discarded = true })
        }
        assertTrue(result.isFailure)
        assertFalse(published)
        assertTrue(discarded)
    }

    @Test fun `write or cancellation failures discard only destination`() = runBlocking {
        for (failure in listOf(IOException("disk full"), CancellationException("cancelled"))) {
            var published = false
            var discarded = false
            val source = byteArrayOf(1, 2, 3)
            val output = object : OutputStream() { override fun write(value: Int) { throw failure } }
            val result = runCatching {
                copyPendingVideo(3, { ByteArrayInputStream(source) }, { output }, { published = true }, { discarded = true })
            }
            assertTrue(result.isFailure)
            assertTrue(discarded)
            assertFalse(published)
            assertArrayEquals(byteArrayOf(1, 2, 3), source)
        }
    }

    @Test fun `publication failure also discards destination`() = runBlocking {
        var discarded = false
        val result = runCatching {
            copyPendingVideo(1, { ByteArrayInputStream(byteArrayOf(1)) }, { ByteArrayOutputStream() }, { error("publish failed") }, { discarded = true })
        }
        assertTrue(result.isFailure)
        assertTrue(discarded)
    }
}
