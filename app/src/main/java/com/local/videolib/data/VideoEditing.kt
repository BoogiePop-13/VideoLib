package com.local.videolib.data

internal fun singleVideoForEditing(videos: List<VideoItem>, selectedIds: Set<Long>): VideoItem? {
    val id = selectedIds.singleOrNull() ?: return null
    return videos.firstOrNull { it.id == id }
}
