package com.local.videolib.ui

import androidx.compose.runtime.mutableStateMapOf
import com.local.videolib.data.PrefsStore

/** Listen before the background read so a late result cannot roll back playback. Main thread only. */
internal class ResumePositionIndex(private val prefs: PrefsStore) : AutoCloseable {
    private val positions = mutableStateMapOf<String, Long>()
    val values: Map<String, Long> get() = positions
    private var beforeSeed: MutableSet<String>? = mutableSetOf()
    val needsSeed: Boolean get() = beforeSeed != null
    private val subscription = prefs.observeResumeChanges { key ->
        when {
            key == null -> {
                positions.clear()
                beforeSeed = null
            }
            needsSeed -> beforeSeed?.add(key)
            else -> update(key)
        }
    }

    fun seed(snapshot: Map<String, Long>) {
        val changed = beforeSeed ?: return
        beforeSeed = null
        positions.putAll(snapshot)
        changed.forEach(::update)
    }

    private fun update(key: String) {
        val ms = prefs.resumePosition(key)
        if (ms > 3_000) positions[key] = ms else positions.remove(key)
    }

    override fun close() = subscription.close()
}
