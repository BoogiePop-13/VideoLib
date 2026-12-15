package com.local.videolib.player

import com.local.videolib.data.LIBRARY_URI_PREFIX

/** Skips identical storage updates without delaying new positions, seeks or completion. */
internal class PlaybackProgressCheckpoint(
    private val save: (String, Long) -> Unit,
    private val clear: (String) -> Unit,
) {
    private data class Entry(val id: String, val positionMs: Long?)
    private var last: Entry? = null

    fun persist(videoId: String?, durationMs: Long, positionMs: Long, ended: Boolean = false) {
        if (videoId == null || !videoId.startsWith(LIBRARY_URI_PREFIX) || durationMs <= 0) return
        val position = if (ended || positionMs >= durationMs - 2_000L) null else positionMs.coerceAtLeast(0)
        val next = Entry(videoId, position)
        if (last == next) return
        if (position == null) clear(videoId) else save(videoId, position)
        last = next
    }
}
