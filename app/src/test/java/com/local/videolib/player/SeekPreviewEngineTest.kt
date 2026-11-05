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
}
