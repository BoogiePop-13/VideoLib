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
        engine.prefetch(previewWarmPositions(durationMs, positionMs))
    }
    fun request(positionMs: Long) {
        engine.request(positionMs)
        if (durationMs > 0) {
            val last = durationMs - 1
            val center = positionMs.coerceIn(0, last)
            engine.prefetch(listOf((center - 1000).coerceAtLeast(0), (center.coerceAtMost(Long.MAX_VALUE - 1000) + 1000).coerceAtMost(last)), priority = true)
        }
    }
    fun nearest(positionMs: Long) = engine.nearest(positionMs)
    fun deactivate() = engine.deactivate()
    fun setActive(active: Boolean) = engine.setActive(active)
    fun close() { engine.close(); scope.cancel() }
}
