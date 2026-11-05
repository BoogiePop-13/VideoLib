package com.local.videolib.data

import android.content.Context
import android.database.Cursor
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class VideoDetails(
    val name: String,
    val location: String,
    val sizeBytes: Long?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val frameRate: Double?,
    val videoMime: String?,
    val audioMime: String?,
    val bitrate: Long?,
    val readable: Boolean,
)

internal fun playbackFrameRate(trackRate: Double?, frameCount: Long?, durationMs: Long?): Double? =
    trackRate?.takeIf { it.isFinite() && it > 0 } ?: if (frameCount != null && frameCount > 0 && durationMs != null && durationMs > 0)
        frameCount * 1000.0 / durationMs else null

internal fun mediaDetailPath(root: String?, relativePath: String?, name: String?, source: String): String {
    val segments = relativePath?.trimEnd('/')?.split('/') ?: return source
    if (root == null || name.isNullOrBlank() || name.any { it == '/' || it == '\\' } ||
        segments.any { it.isBlank() || it == "." || it == ".." || '\\' in it }) return source
    return root.trimEnd('/') + "/" + segments.joinToString("/") + "/" + name
}

/** Reads only the requested item. Provider metadata is optional, especially for external content URIs. */
suspend fun readVideoDetails(context: Context, uri: Uri, fallbackName: String): VideoDetails = withContext(Dispatchers.IO) {
    var name = fallbackName.ifBlank { "视频" }
    var size: Long? = null
    var relativePath: String? = null
    var volume: String? = null
    var duration: Long? = null
    var width: Int? = null
    var height: Int? = null
    var frameCount: Long? = null
    var frameRate: Double? = null
    var videoMime: String? = null
    var audioMime: String? = null
    var bitrate: Long? = null
    var readable = false
    val mediaStore = uri.authority == MediaStore.AUTHORITY
    val projection = mutableListOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    if (mediaStore) projection += listOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.VOLUME_NAME)
    runCatching {
        context.contentResolver.query(uri, projection.toTypedArray(), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                name = cursor.text(OpenableColumns.DISPLAY_NAME)?.takeIf { it.isNotBlank() } ?: name
                size = cursor.text(OpenableColumns.SIZE)?.toLongOrNull()?.takeIf { it >= 0 }
                relativePath = cursor.text(MediaStore.MediaColumns.RELATIVE_PATH)
                volume = cursor.text(MediaStore.MediaColumns.VOLUME_NAME)
                readable = true
            }
        }
    }
    currentCoroutineContext().ensureActive()
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("video/") && videoMime == null) {
                videoMime = mime
                width = format.number(MediaFormat.KEY_WIDTH)?.toInt()?.takeIf { it > 0 }
                height = format.number(MediaFormat.KEY_HEIGHT)?.toInt()?.takeIf { it > 0 }
                frameRate = format.number(MediaFormat.KEY_FRAME_RATE)?.toDouble()
            } else if (mime.startsWith("audio/") && audioMime == null) audioMime = mime
        }
        readable = true
    } catch (_: Exception) { /* Basic provider fields can still be shown. */ }
    finally { runCatching { extractor.release() } }
    currentCoroutineContext().ensureActive()
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        fun value(key: Int) = retriever.extractMetadata(key)?.toLongOrNull()?.takeIf { it > 0 }
        duration = value(MediaMetadataRetriever.METADATA_KEY_DURATION)
        bitrate = value(MediaMetadataRetriever.METADATA_KEY_BITRATE)
        width = width ?: value(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt()
        height = height ?: value(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt()
        frameCount = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
        readable = true
    } catch (_: Exception) { /* A missing codec field is represented as unknown. */ }
    finally { runCatching { retriever.release() } }
    currentCoroutineContext().ensureActive()
    val root = if (mediaStore && volume != null) context.getSystemService(StorageManager::class.java)
        .storageVolumes.firstOrNull { it.mediaStoreVolumeName == volume }?.directory?.absolutePath else null
    VideoDetails(name, mediaDetailPath(root, relativePath, name, uri.toString()), size, duration, width, height,
        playbackFrameRate(frameRate, frameCount, duration), videoMime, audioMime, bitrate, readable)
}

private fun Cursor.text(column: String): String? = getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let { getString(it) }
private fun MediaFormat.number(key: String): Number? = if (containsKey(key)) runCatching { getNumber(key) }.getOrNull() else null
