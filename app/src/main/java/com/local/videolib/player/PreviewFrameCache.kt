package com.local.videolib.player

internal fun previewBucket(positionMs: Long): Long = positionMs.coerceAtLeast(0) / 1000 * 1000

internal class PreviewFrameCache<T>(private val capacity: Int = 128) {
    private val frames = LinkedHashMap<Long, T>(capacity, 0.75f, true)
    operator fun get(key: Long): T? = frames[key]
    fun put(key: Long, value: T) {
        frames[key] = value
        while (frames.size > capacity) frames.remove(frames.keys.first())
    }
    fun nearest(key: Long, tolerance: Long): Pair<Long, T>? {
        val nearest = frames.keys.minByOrNull { kotlin.math.abs(it - key) } ?: return null
        if (kotlin.math.abs(nearest - key) > tolerance) return null
        return nearest to frames.getValue(nearest)
    }
}
