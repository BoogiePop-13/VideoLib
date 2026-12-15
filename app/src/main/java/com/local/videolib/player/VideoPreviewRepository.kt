package com.local.videolib.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** Lifetime follows the video screen, rather than an individual drag gesture. */
internal class VideoPreviewRepository(context: Context, private val uri: Uri?) {
    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var retriever: MediaMetadataRetriever? = null
    private var sourceFailed = false
    private var durationMs = 0L
    private var broadWarmupRequested = false
    private val engine = SeekPreviewEngine<Bitmap>(scope, ::read, dispose = { runCatching { retriever?.release() }; retriever = null })
    val frame = engine.frame

    private fun read(timeMs: Long): Bitmap? {
        if (uri == null || sourceFailed) return null
        if (retriever == null) {
            val reader = MediaMetadataRetriever()
            try { reader.setDataSource(context, uri); retriever = reader }
            catch (_: Exception) { sourceFailed = true; runCatching { reader.release() }; return null }
        }
        return try {
            retriever?.getScaledFrameAtTime(timeMs.coerceAtMost(Long.MAX_VALUE / 1000) * 1000,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 192, 108)
        } catch (_: Exception) { null }
    }

    fun warm(durationMs: Long, positionMs: Long) {
        this.durationMs = durationMs
        engine.prefetch(nearbyPreviewPositions(durationMs, positionMs))
    }
    fun request(positionMs: Long) {
        engine.request(positionMs)
        if (durationMs > 0) {
            val nearby = nearbyPreviewPositions(durationMs, positionMs)
            engine.prefetch(nearby.drop(1), priority = true)
            if (!broadWarmupRequested) {
                broadWarmupRequested = true
                engine.prefetch(previewWarmPositions(durationMs, positionMs).drop(nearby.size))
            }
        }
    }
    fun nearest(positionMs: Long) = engine.nearest(positionMs)
    fun deactivate() { broadWarmupRequested = false; engine.deactivate() }
    fun setActive(active: Boolean) {
        if (!active) broadWarmupRequested = false
        engine.setActive(active)
    }
    fun close() { engine.close(); scope.cancel() }
}
