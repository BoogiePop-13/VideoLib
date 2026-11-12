package com.local.videolib.player

/** Skips identical storage updates without delaying new positions, seeks or completion. */
internal class PlaybackProgressCheckpoint(
    private val save: (Long, Long) -> Unit,
    private val clear: (Long) -> Unit,
) {
    private data class Entry(val id: Long, val positionMs: Long?)
    private var last: Entry? = null

    fun persist(videoId: Long?, durationMs: Long, positionMs: Long, ended: Boolean = false) {
        if (videoId == null || videoId < 0 || durationMs <= 0) return
        val position = if (ended || positionMs >= durationMs - 2_000L) null else positionMs.coerceAtLeast(0)
        val next = Entry(videoId, position)
        if (last == next) return
        if (position == null) clear(videoId) else save(videoId, position)
        last = next
    }
}
