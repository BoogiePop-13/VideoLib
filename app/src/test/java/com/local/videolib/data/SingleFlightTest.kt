package com.local.videolib.data

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class SingleFlightTest {

    @Test
    fun `cancelling the last caller stops its load and allows a fresh request`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val flight = SingleFlight<String, String>(CoroutineScope(coroutineContext + owner))
            val started = CompletableDeferred<Unit>()
            val stopped = CompletableDeferred<Unit>()
            val loads = AtomicInteger()
            try {
                val first = async(start = CoroutineStart.UNDISPATCHED) {
                    flight.getOrLoad("offscreen_video") {
                        loads.incrementAndGet()
                        started.complete(Unit)
                        try {
                            awaitCancellation()
                        } finally {
                            stopped.complete(Unit)
                        }
                    }
                }
                started.await()

                first.cancelAndJoin()
                stopped.await()
                val next = flight.getOrLoad("offscreen_video") {
                    loads.incrementAndGet()
                    "visible thumbnail"
                }

                assertEquals("visible thumbnail", next)
                assertEquals(2, loads.get())
            } finally {
                owner.cancelAndJoin()
            }
        }
    }

    @Test
    fun `concurrent requests for one key share the same load`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val flight = SingleFlight<String, String>(CoroutineScope(coroutineContext + owner))
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val loads = AtomicInteger()
            try {
                val first = async(start = CoroutineStart.UNDISPATCHED) {
                    flight.getOrLoad("video_300") {
                        loads.incrementAndGet()
                        started.complete(Unit)
                        release.await()
                        "thumbnail"
                    }
                }
                started.await()
                val second = async(start = CoroutineStart.UNDISPATCHED) {
                    flight.getOrLoad("video_300") {
                        loads.incrementAndGet()
                        "duplicate load"
                    }
                }

                release.complete(Unit)

                assertEquals("thumbnail", first.await())
                assertEquals("thumbnail", second.await())
                assertEquals(1, loads.get())
            } finally {
                owner.cancelAndJoin()
            }
        }
    }

    @Test
    fun `cancelling the first caller keeps the shared load alive for another caller`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val flight = SingleFlight<String, String>(CoroutineScope(coroutineContext + owner))
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val loads = AtomicInteger()
            try {
                val first = async(start = CoroutineStart.UNDISPATCHED) {
                    flight.getOrLoad("video_500") {
                        loads.incrementAndGet()
                        started.complete(Unit)
                        release.await()
                        "thumbnail"
                    }
                }
                started.await()
                val second = async(start = CoroutineStart.UNDISPATCHED) {
                    flight.getOrLoad("video_500") {
                        loads.incrementAndGet()
                        "duplicate load"
                    }
                }

                first.cancelAndJoin()
                release.complete(Unit)

                assertEquals("thumbnail", second.await())
                assertEquals(1, loads.get())
            } finally {
                owner.cancelAndJoin()
            }
        }
    }

    @Test
    fun `a failed load does not prevent a later retry`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val flight = SingleFlight<String, String>(CoroutineScope(coroutineContext + owner))
            val failure = IllegalStateException("cannot read video")
            val loads = AtomicInteger()
            try {
                val first = runCatching {
                    flight.getOrLoad("video_720") {
                        loads.incrementAndGet()
                        throw failure
                    }
                }
                val retry = flight.getOrLoad("video_720") {
                    loads.incrementAndGet()
                    "recovered thumbnail"
                }

                assertEquals(failure.javaClass, first.exceptionOrNull()?.javaClass)
                assertEquals(failure.message, first.exceptionOrNull()?.message)
                assertEquals("recovered thumbnail", retry)
                assertEquals(2, loads.get())
            } finally {
                owner.cancelAndJoin()
            }
        }
    }

    @Test
    fun `a slow key does not block a different key`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val flight = SingleFlight<String, String>(CoroutineScope(coroutineContext + owner))
            val firstStarted = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            try {
                val first = async(start = CoroutineStart.UNDISPATCHED) {
                    flight.getOrLoad("first_video") {
                        firstStarted.complete(Unit)
                        releaseFirst.await()
                        "first thumbnail"
                    }
                }
                firstStarted.await()

                val secondResult = flight.getOrLoad("second_video") { "second thumbnail" }
                assertEquals("second thumbnail", secondResult)

                releaseFirst.complete(Unit)
                assertEquals("first thumbnail", first.await())
            } finally {
                owner.cancelAndJoin()
            }
        }
    }

    @Test
    fun `a completed request does not replace a later load for the same key`() = runBlocking {
        withTimeout(5_000L) {
            val owner = SupervisorJob()
            val flight = SingleFlight<String, String>(CoroutineScope(coroutineContext + owner))
            val loads = AtomicInteger()
            try {
                val first = flight.getOrLoad("video_300") {
                    loads.incrementAndGet()
                    "first thumbnail"
                }
                val next = flight.getOrLoad("video_300") {
                    loads.incrementAndGet()
                    "updated thumbnail"
                }

                assertEquals("first thumbnail", first)
                assertEquals("updated thumbnail", next)
                assertEquals(2, loads.get())
            } finally {
                owner.cancelAndJoin()
            }
        }
    }
}
