package com.local.videolib.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal data class CachedPreview<T>(val timeMs: Long, val value: T?)

/** One serialized decoder; cache hits never wait for it. A newer request replaces queued work. */
internal class SeekPreviewEngine<T>(scope: CoroutineScope, private val read: suspend (Long) -> T?,
    private val dispose: () -> Unit = {}, private val afterDecode: (Long) -> Unit = {}) {
    private val lock = Any()
    private val cache = PreviewFrameCache<T>(128)
    private val signal = Channel<Unit>(Channel.CONFLATED)
    private val warmQueue = linkedSetOf<Long>()
    private var target: Long? = null
    private var pending: Long? = null
    private var active = true
    private var releaseRequested = false
    private val output = MutableStateFlow<CachedPreview<T>?>(null)
    val frame: StateFlow<CachedPreview<T>?> = output

    private val worker = scope.launch {
        try {
            for (ignored in signal) {
                while (isActive) {
                    val release = synchronized(lock) { releaseRequested.also { releaseRequested = false } }
                    // Reader release is serialized with decoding; never race a native getFrame call.
                    if (release) dispose()
                    val time = synchronized(lock) {
                        if (!active) null else pending?.also { pending = null }
                            ?: warmQueue.firstOrNull()?.also { warmQueue.remove(it) }
                    } ?: break
                    val cached = synchronized(lock) { cache[time] }
                    val result = cached ?: read(time)
                    currentCoroutineContext().ensureActive()
                    synchronized(lock) {
                        if (result != null) cache.put(time, result)
                        if (target == time) output.value = CachedPreview(time, result)
                    }
                    if (cached == null) afterDecode(time)
                }
            }
        } finally { dispose() }
    }

    fun request(positionMs: Long) {
        val time = previewBucket(positionMs)
        synchronized(lock) {
            if (!active) return
            target = time
            val cached = cache[time]
            if (cached != null) { pending = null; output.value = CachedPreview(time, cached) }
            else pending = time
        }
        signal.trySend(Unit)
    }

    fun prefetch(positions: List<Long>, priority: Boolean = false) {
        synchronized(lock) {
            if (!active) return
            val missing = positions.filter { it >= 0 }.map(::previewBucket).filter { cache[it] == null }
            val ordered = if (priority) missing + warmQueue else warmQueue + missing
            warmQueue.clear()
            warmQueue.addAll(ordered.distinct().take(96))
        }
        signal.trySend(Unit)
    }

    fun nearest(positionMs: Long, toleranceMs: Long = 2000): CachedPreview<T>? = synchronized(lock) {
        cache.nearest(previewBucket(positionMs), toleranceMs)?.let { CachedPreview(it.first, it.second) }
    }

    fun deactivate() { synchronized(lock) { target = null; pending = null; warmQueue.clear() } }

    fun setActive(value: Boolean) {
        synchronized(lock) {
            if (active == value) return
            active = value
            if (!value) {
                target = null
                pending = null
                warmQueue.clear()
                releaseRequested = true
            }
        }
        signal.trySend(Unit)
    }
    fun close() { signal.close(); worker.cancel() }
    suspend fun join() { worker.join() }
}

internal fun nearbyPreviewPositions(durationMs: Long, positionMs: Long): List<Long> {
    if (durationMs <= 0) return emptyList()
    val last = durationMs - 1
    val center = positionMs.coerceIn(0, last)
    return listOf(center, (center - 1_000).coerceAtLeast(0),
        (center.coerceAtMost(Long.MAX_VALUE - 1_000) + 1_000).coerceAtMost(last)).map(::previewBucket).distinct()
}

internal fun previewWarmPositions(durationMs: Long, positionMs: Long): List<Long> {
    if (durationMs <= 0) return emptyList()
    val last = durationMs - 1
    val positions = nearbyPreviewPositions(durationMs, positionMs).toMutableList()
    positions.addAll(listOf(0, last))
    for (divisor in listOf(2, 4, 8, 16, 32)) {
        for (i in 1 until divisor step 2) positions += (last.toDouble() * i / divisor).toLong()
    }
    return positions.map(::previewBucket).distinct()
}
