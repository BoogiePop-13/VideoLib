package com.local.videolib.data

import android.content.Context

class HiddenFolderStore(context: Context) {

    private val prefs = context.getSharedPreferences("hidden_folders", Context.MODE_PRIVATE)

    fun load(): Set<Long> =
        prefs.getStringSet(KEY, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    fun save(ids: Set<Long>) {
        prefs.edit().putStringSet(KEY, ids.map { it.toString() }.toSet()).apply()
    }

    private companion object {
        const val KEY = "ids"
    }
}
