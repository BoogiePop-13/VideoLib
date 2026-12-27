package com.local.videolib.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Test

class PendingVideoCopyTest {
    @Test fun stalledReadStopsBeforeAnotherAttemptAndDiscardsCopy() = runBlocking {
        var reads = 0
        var discarded = 0
        val source = object : InputStream() {
            override fun read(): Int = error("不应逐字节读取")
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                // 第二次返回文件结束，避免回归测试本身陷入死循环。
                return if (++reads == 1) 0 else -1
            }
        }
        val failure = runCatching {
            copyPendingVideo(1, { source }, { ByteArrayOutputStream() },
                { fail("不应发布副本") }, { discarded++ })
        }.exceptionOrNull()
        assertEquals(1, reads)
        assertTrue(failure is IOException)
        assertEquals(1, discarded)
    }

    @Test fun growingSourceIsRejectedBeforeWritingExcessData() = runBlocking {
        val output = ByteArrayOutputStream()
        var discarded = false
        val failure = runCatching {
            copyPendingVideo(2, { ByteArrayInputStream(byteArrayOf(1, 2, 3)) }, { output },
                { fail("不应发布副本") }, { discarded = true })
        }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertEquals(0, output.size())
        assertTrue(discarded)
    }

    @Test fun discardFailureDoesNotReplaceCancellation() = runBlocking {
        val cancel = CancellationException("取消复制")
        val cleanup = IOException("清理失败")
        val failure = runCatching {
            copyPendingVideo(1, { throw cancel }, { ByteArrayOutputStream() },
                { fail("不应发布副本") }, { throw cleanup })
        }.exceptionOrNull()
        assertSame(cancel, failure)
        assertSame(cleanup, cancel.suppressed.single())
    }

    @Test fun commitCallbackFailureCannotDiscardPublishedVideo() = runBlocking {
        var published = false
        var discarded = false
        val failure = runCatching {
            copyPendingVideo(1, { ByteArrayInputStream(byteArrayOf(1)) }, { ByteArrayOutputStream() },
                { published = true }, { discarded = true }, onCommitted = { error("记录进度失败") })
        }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertTrue(published)
        assertFalse(discarded)
    }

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
