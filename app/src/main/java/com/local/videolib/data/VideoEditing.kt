package com.local.videolib.data

internal fun singleVideoForEditing(videos: List<VideoItem>, selectedIds: Set<String>): VideoItem? {
    val id = selectedIds.singleOrNull() ?: return null
    return videos.singleOrNull { it.uriString == id }
}
