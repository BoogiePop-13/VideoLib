package com.local.videolib.player

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackArtworkTest {
    @Test
    fun `only the latest deferred cover starts and only once when playback is ready`() = runBlocking {
        val reads = mutableListOf<String>()
        val published = mutableListOf<String>()
        val artwork = PlaybackArtwork(this, { key -> reads += key; byteArrayOf(1) }) { key, _ -> published += key }
        artwork.load("old", ready = false)
        artwork.load("current", ready = false)
        yield()
        assertTrue(reads.isEmpty())
        artwork.onPlaybackReady()
        artwork.onPlaybackReady()
        yield()
        artwork.onPlaybackReady()
        yield()
        assertEquals(listOf("current"), reads)
        assertEquals(reads, published)
    }

    @Test
    fun `cover is published for the video that requested it`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val result = CompletableDeferred<Pair<String, ByteArray>>()
            try {
                val artwork = PlaybackArtwork(CoroutineScope(coroutineContext + owner), { byteArrayOf(1, 2) }) { key, data -> result.complete(key to data) }
                artwork.load("video-a")
                val value = result.await()
                assertEquals("video-a", value.first)
                assertTrue(value.second.contentEquals(byteArrayOf(1, 2)))
            } finally { owner.cancelAndJoin() }
        }
    }

    @Test
    fun `changing videos cancels the previous request`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val started = CompletableDeferred<Unit>()
            val cancelled = CompletableDeferred<Unit>()
            val result = CompletableDeferred<String>()
            try {
                val artwork = PlaybackArtwork(CoroutineScope(coroutineContext + owner), { key ->
                    if (key == "video-a") {
                        started.complete(Unit)
                        try { CompletableDeferred<Unit>().await() } finally { cancelled.complete(Unit) }
                    }
                    byteArrayOf(1)
                }) { key, _ -> result.complete(key) }
                artwork.load("video-a")
                started.await()
                artwork.load("video-b")
                assertEquals("video-b", result.await())
                cancelled.await()
            } finally { owner.cancelAndJoin() }
        }
    }

    @Test
    fun `late non cancellable artwork cannot replace the new video cover`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val finished = CompletableDeferred<Unit>()
            val result = CompletableDeferred<Unit>()
            val published = mutableListOf<String>()
            try {
                val artwork = PlaybackArtwork(CoroutineScope(coroutineContext + owner), { key ->
                    if (key == "video-a") {
                        started.complete(Unit)
                        withContext(NonCancellable) { release.await() }
                        finished.complete(Unit)
                    }
                    byteArrayOf(1)
                }) { key, _ -> published += key; result.complete(Unit) }
                artwork.load("video-a")
                started.await()
                artwork.load("video-b")
                result.await()
                release.complete(Unit)
                finished.await()
                yield()
                assertEquals(listOf("video-b"), published)
            } finally { release.complete(Unit); owner.cancelAndJoin() }
        }
    }

    @Test
    fun `missing and empty artwork leave metadata untouched`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val published = mutableListOf<String>()
            try {
                val artwork = PlaybackArtwork(CoroutineScope(coroutineContext + owner), { key -> if (key == "missing") null else byteArrayOf() }) { key, _ -> published += key }
                artwork.load("missing")
                yield()
                artwork.load("empty")
                yield()
                assertTrue(published.isEmpty())
            } finally { owner.cancelAndJoin() }
        }
    }

    @Test
    fun `unreadable cover does not prevent the next request`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val result = CompletableDeferred<String>()
            val published = mutableListOf<String>()
            try {
                val artwork = PlaybackArtwork(CoroutineScope(coroutineContext + owner), { key ->
                    if (key == "broken") throw IllegalStateException("Unreadable thumbnail")
                    byteArrayOf(1)
                }) { key, _ -> published += key; result.complete(key) }
                artwork.load("broken")
                yield()
                assertTrue(published.isEmpty())
                artwork.load("valid")
                assertEquals("valid", result.await())
            } finally { owner.cancelAndJoin() }
        }
    }

    @Test
    fun `service scope disposal prevents late publication`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val published = mutableListOf<String>()
            try {
                val artwork = PlaybackArtwork(CoroutineScope(coroutineContext + owner), {
                    started.complete(Unit)
                    withContext(NonCancellable) { release.await() }
                    byteArrayOf(1)
                }) { key, _ -> published += key }
                artwork.load("video")
                started.await()
                owner.cancel()
                release.complete(Unit)
                owner.join()
                assertTrue(published.isEmpty())
            } finally { release.complete(Unit); owner.cancelAndJoin() }
        }
    }
}
