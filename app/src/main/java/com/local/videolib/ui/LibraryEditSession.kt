package com.local.videolib.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.local.videolib.data.LibrarySelection

/** Empty selection is a valid edit mode. A closed session never retains hidden selections. */
internal class LibraryEditSession {
    private sealed interface Target
    private data class Videos(val keys: Set<String>) : Target
    private data class Folders(val ids: Set<Long>) : Target
    private var target by mutableStateOf<Target?>(null)

    val videoSelecting get() = target is Videos
    val folderSelecting get() = target is Folders
    val videos get() = (target as? Videos)?.keys.orEmpty()
    val folderSelection get() = (target as? Folders)?.ids.orEmpty()

    fun clear() { target = null }
    fun startFolder(id: Long) { target = Folders(setOf(id)) }
    fun toggleFolder(id: Long) { target = Folders(folderSelection.toggled(id)) }
    fun toggleVideo(key: String) { target = Videos(videos.toggled(key)) }
    fun toggleAllFolders(candidates: Set<Long>) {
        target = Folders(LibrarySelection.toggleAll(folderSelection, candidates))
    }
    fun toggleAllVideos(candidates: Set<String>) {
        target = Videos(LibrarySelection.toggleAll(videos, candidates))
    }

    fun retainAvailable(keys: Set<String>, folders: Set<Long>) {
        when (val current = target) {
            is Videos -> target = Videos(current.keys.intersect(keys))
            is Folders -> target = Folders(current.ids.intersect(folders))
            null -> Unit
        }
    }

    private fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item
}
