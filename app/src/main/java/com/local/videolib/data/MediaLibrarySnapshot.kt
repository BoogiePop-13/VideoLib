package com.local.videolib.data

import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class MediaLibraryStamp(val version: String, val generation: Long)

internal interface MediaLibrarySource {
    suspend fun volumes(): Set<String>
    suspend fun stamp(volume: String): MediaLibraryStamp?
    suspend fun videos(volume: String, afterGeneration: Long? = null, ids: Set<Long>? = null): List<VideoItem>
    suspend fun ids(volume: String): Set<Long>
}

/** Keeps metadata per volume; an ID-only sweep also detects deletion and changed partial grants. */
internal class MediaLibrarySnapshot(private val source: MediaLibrarySource) {
    private data class Volume(val stamp: MediaLibraryStamp?, val videos: Map<Long, VideoItem>)
    private val mutex = Mutex()
    private var volumes: Map<String, Volume> = emptyMap()
    private var published: List<VideoItem> = emptyList()

    suspend fun refresh(): List<VideoItem> = mutex.withLock {
        val next = linkedMapOf<String, Volume>()
        for (name in source.volumes().sorted()) next[name] = readVolume(name, volumes[name])
        currentCoroutineContext().ensureActive()
        val changed = next.keys != volumes.keys || next.any { (name, value) ->
            value.videos !== volumes[name]?.videos
        }
        val result = if (changed) next.values.flatMap { it.videos.values }
            .sortedByDescending { it.dateModified } else published
        currentCoroutineContext().ensureActive()
        // A failed/cancelled refresh must not consume any volume's checkpoint.
        volumes = next
        published = result
        result
    }

    private suspend fun readVolume(name: String, previous: Volume?): Volume {
        repeat(2) { attempt ->
            // Capture BEFORE reading: changes during the queries must remain eligible next time.
            val before = source.stamp(name)
            val old = previous?.stamp
            val incremental = attempt == 0 && before != null && old != null &&
                before.version == old.version && before.generation >= old.generation
            val rows = if (incremental) {
                val merged = requireNotNull(previous).videos.toMutableMap()
                if (before!!.generation > old!!.generation) {
                    source.videos(name, afterGeneration = old.generation).forEach { merged[it.id] = it }
                }
                val visibleIds = source.ids(name)
                merged.keys.retainAll(visibleIds)
                // Partial photo/video grants can reveal OLD rows without advancing generation.
                (visibleIds - merged.keys).chunked(500).forEach { batch ->
                    source.videos(name, ids = batch.toSet()).forEach { merged[it.id] = it }
                }
                merged
            } else source.videos(name).associateBy { it.id }
            val after = source.stamp(name)
            if (before != null && (after == null || before.version != after.version ||
                    after.generation < before.generation)) return@repeat
            val stable = previous?.videos?.takeIf { it == rows } ?: rows
            return Volume(before, stable)
        }
        throw IOException("MediaStore changed while reading volume $name")
    }
}
