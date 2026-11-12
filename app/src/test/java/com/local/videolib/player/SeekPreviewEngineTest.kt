package com.local.videolib.player

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.*
import org.junit.Test

class SeekPreviewEngineTest {
    @Test fun `cached frame returns immediately even while another decode is blocked`() = runBlocking {
        withTimeout(5000) {
            val decoded = Channel<Long>(Channel.UNLIMITED)
            val release = CompletableDeferred<Unit>()
            val engine = SeekPreviewEngine<String>(this, { time ->
                if (time == 1000L) release.await()
                decoded.trySend(time)
                "$time"
            })
            try {
                engine.request(0)
                assertEquals(0L, decoded.receive())
                yield()
                engine.request(1000)
                yield()
                engine.request(0)
                assertEquals(0L, engine.frame.value?.timeMs)
                assertEquals("0", engine.frame.value?.value)
            } finally { release.complete(Unit); engine.close(); engine.join() }
        }
    }

    @Test fun `new target replaces queued target and stale decode is cached without publication`() = runBlocking {
        withTimeout(5000) {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val finished = Channel<Long>(Channel.UNLIMITED)
            val engine = SeekPreviewEngine<String>(this, { time ->
                if (time == 0L) { started.complete(Unit); release.await() }
                "$time"
            }, afterDecode = { finished.trySend(it) })
            try {
                engine.request(0); started.await()
                engine.request(1000); engine.request(2000)
                release.complete(Unit)
                assertEquals(0L, finished.receive())
                assertEquals(2000L, finished.receive())
                assertEquals(2000L, engine.frame.value?.timeMs)
                engine.request(0)
                assertEquals("0", engine.frame.value?.value)
                assertTrue(finished.tryReceive().isFailure)
            } finally { release.complete(Unit); engine.close(); engine.join() }
        }
    }

    @Test fun `prewarm covers video ends and remains bounded on long videos`() {
        val positions = previewWarmPositions(3_600_000, 123_000)
        assertTrue(positions.size <= 40)
        assertEquals(123_000L, positions.first())
        assertTrue(0L in positions)
        assertTrue(3_599_000L in positions)
        assertTrue(positions.all { it in 0 until 3_600_000 })
        assertTrue(previewWarmPositions(0, 0).isEmpty())
    }

    @Test fun `ending a gesture drops queued prefetches but retains the completed frame cache`() = runBlocking {
        withTimeout(5000) {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val finished = Channel<Long>(Channel.UNLIMITED)
            val engine = SeekPreviewEngine<String>(this, { time ->
                if (time == 0L) { started.complete(Unit); release.await() }
                "$time"
            }, afterDecode = { finished.trySend(it) })
            try {
                engine.prefetch(listOf(0, 1000, 2000)); started.await()
                engine.deactivate()
                release.complete(Unit)
                assertEquals(0L, finished.receive())
                yield()
                assertTrue(finished.tryReceive().isFailure)
                engine.request(0)
                assertEquals("0", engine.frame.value?.value)
            } finally { release.complete(Unit); engine.close(); engine.join() }
        }
    }

    @Test fun `backgrounding releases the reader after inflight decode and ignores hidden requests`() = runBlocking {
        withTimeout(5000) {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val finished = Channel<Long>(Channel.UNLIMITED)
            val disposed = Channel<Unit>(Channel.UNLIMITED)
            var reading = false
            val engine = SeekPreviewEngine<String>(this, { time ->
                reading = true
                if (time == 0L) { started.complete(Unit); release.await() }
                reading = false
                "$time"
            }, dispose = { assertFalse(reading); disposed.trySend(Unit) }, afterDecode = { finished.trySend(it) })
            try {
                engine.prefetch(listOf(0, 1000)); started.await()
                engine.setActive(false)
                engine.request(2000); engine.prefetch(listOf(3000))
                assertTrue(disposed.tryReceive().isFailure)
                release.complete(Unit)
                assertEquals(0L, finished.receive())
                disposed.receive()
                yield()
                assertTrue(finished.tryReceive().isFailure)
                engine.setActive(true)
                engine.request(0)
                assertEquals("0", engine.frame.value?.value)
                engine.request(2000)
                assertEquals(2000L, finished.receive())
            } finally { release.complete(Unit); engine.close(); engine.join() }
        }
    }
}
