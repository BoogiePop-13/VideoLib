package com.local.videolib.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle

/** null means closed. An empty string means an open field awaiting input. */
internal class LibrarySearch(private val state: SavedStateHandle, private val key: String) {
    private var text by mutableStateOf(state.get<String>(key))
    val active: Boolean get() = text != null
    val query: String get() = text.orEmpty()

    fun update(value: String) {
        text = value
        state[key] = value
    }

    fun toggle() {
        if (active) close() else update("")
    }

    fun close() {
        text = null
        state.remove<String>(key)
    }
}
