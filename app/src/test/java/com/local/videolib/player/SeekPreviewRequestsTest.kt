package com.local.videolib.player

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.*
import org.junit.Test

class SeekPreviewRequestsTest {
    @Test fun `ending drag keeps its frame cached without publishing an inactive preview`() = runBlocking {
        withTimeout(5000) {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val decoded = Channel<Long>(Channel.UNLIMITED)
            var reads = 0
            val engine = SeekPreviewEngine<String>(this, { time ->
                reads++; started.complete(Unit); release.await(); "$time"
            }, afterDecode = { decoded.trySend(it) })
            try {
                engine.request(1000); started.await()
                engine.deactivate()
                release.complete(Unit); decoded.receive()
                assertNull(engine.frame.value)
                engine.request(1000)
                assertEquals("1000", engine.frame.value?.value)
                assertEquals(1, reads)
            } finally { release.complete(Unit); engine.close(); engine.join() }
        }
    }

    @Test fun `native decoder is released only after an in flight extraction finishes`() = runBlocking {
        withTimeout(5000) {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            var disposed = false
            var readFinished = false
            val engine = SeekPreviewEngine<String>(this, {
                started.complete(Unit)
                withContext(NonCancellable) { release.await() }
                readFinished = true
                "frame"
            }, dispose = { assertTrue(readFinished); disposed = true })
            try {
                engine.request(0); started.await()
                engine.close()
                assertFalse(disposed)
                release.complete(Unit); engine.join()
                assertTrue(disposed)
                assertNull(engine.frame.value)
            } finally { release.complete(Unit); engine.close(); engine.join() }
        }
    }
}
