package com.local.videolib.data

import android.content.ContentValues
import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable

data class VideoChange(val video: VideoItem, val name: String, val path: String)

/** Only MediaStore video rows are modified. A directory itself is never renamed or deleted. */
class MediaFileManager(context: Context) {
    private val resolver = context.applicationContext.contentResolver

    private fun requireUnchanged(video: VideoItem) {
        resolver.query(video.uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.SIZE), null, null, null)?.use { cursor ->
            require(cursor.moveToFirst() && cursor.getString(0) == video.name &&
                cursor.getString(1) == video.relativePath && cursor.getLong(2) == video.sizeBytes) {
                "源视频已发生变化，请刷新后重试"
            }
        } ?: error("源视频已失效")
    }

    private fun names(volume: String, path: String): Set<String> {
        val names = HashSet<String>()
        resolver.query(
            MediaStore.Files.getContentUri(volume), arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?", arrayOf(path), null,
        )?.use { cursor -> while (cursor.moveToNext()) names += cursor.getString(0).orEmpty() }
        return names
    }

    // Source: https://developer.android.com/training/data-storage/shared/media#update-item
    suspend fun change(change: VideoChange, onCommitted: () -> Unit = {}) = withContext(Dispatchers.IO) {
        val video = change.video
        val path = MediaPaths.path(change.path)
        val name = MediaPaths.videoName(change.name, video.name)
        requireUnchanged(video)
        require(path != video.relativePath || name != video.name) { "名称和位置未改变" }
        require(names(video.volumeName, path).none { it.equals(name, true) &&
            !(path == video.relativePath && it == video.name) }) { "目标目录已有同名文件，请换个名称" }
        currentCoroutineContext().ensureActive()
        withContext(NonCancellable) {
            check(resolver.update(video.uri, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.RELATIVE_PATH, path)
            }, null, null) == 1) { "视频已失效或无法修改" }
            onCommitted()
        }
    }

    suspend fun move(video: VideoItem, volume: String, path: String, onCommitted: () -> Unit = {}) {
        require(volume == video.volumeName) { "移动暂不支持跨存储设备，请先复制" }
        val destination = withContext(Dispatchers.IO) {
            MediaPaths.availableName(video.name, names(volume, path))
        }
        change(VideoChange(video, destination, path), onCommitted)
    }

    // Publish only after a complete copy. Never modify or delete the source.
    // https://developer.android.com/training/data-storage/shared/media#toggle-pending-status
    suspend fun copy(video: VideoItem, volume: String, destination: String, onProgress: (Long) -> Unit = {}, onCommitted: () -> Unit = {}) = withContext(Dispatchers.IO) {
        val path = MediaPaths.path(destination)
        requireUnchanged(video)
        val name = MediaPaths.availableName(video.name, names(volume, path))
        val created = resolver.insert(MediaStore.Video.Media.getContentUri(volume), ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.RELATIVE_PATH, path)
            put(MediaStore.MediaColumns.MIME_TYPE, video.mimeType)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }, Bundle().apply { putParcelable(MediaStore.QUERY_ARG_RELATED_URI, video.uri) })
            ?: error("无法创建副本")
        copyPendingVideo(
            expectedBytes = video.sizeBytes,
            source = { resolver.openInputStream(video.uri) },
            destination = { resolver.openOutputStream(created, "w") },
            publish = { check(resolver.update(created, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1) },
            discard = { resolver.delete(created, null, null) },
            onProgress = onProgress,
            onCommitted = onCommitted,
        )
    }
}
