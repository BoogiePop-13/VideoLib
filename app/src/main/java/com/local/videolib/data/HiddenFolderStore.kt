package com.local.videolib.data

import android.content.Context

class HiddenFolderStore(context: Context) {

    private val prefs = context.getSharedPreferences("hidden_folders", Context.MODE_PRIVATE)

    fun load(): Set<Long> =
        prefs.getStringSet(KEY, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    fun save(ids: Set<Long>) {
        prefs.edit().putStringSet(KEY, ids.map { it.toString() }.toSet()).apply()
    }

    internal fun update(transform: (Set<Long>) -> Set<Long>): Set<Long> = synchronized(prefs) {
        val current = load()
        val next = transform(current)
        if (next != current) save(next)
        next
    }

    private companion object {
        const val KEY = "ids"
    }
}
