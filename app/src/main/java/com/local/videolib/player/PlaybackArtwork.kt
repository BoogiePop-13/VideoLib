package com.local.videolib.player

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Only the latest video's cover may reach the media session. */
internal class PlaybackArtwork(
    private val scope: CoroutineScope,
    private val read: suspend (String) -> ByteArray?,
    private val publish: (String, ByteArray) -> Unit,
) {
    private var request: Job? = null

    // The fallback thumbnail reader may need its own decoder. Give playback priority.
    fun onPlaybackReady() {
        request?.start()
    }

    fun load(key: String, ready: Boolean = true) {
        request?.cancel()
        request = scope.launch(start = if (ready) CoroutineStart.DEFAULT else CoroutineStart.LAZY) {
            val data = try {
                read(key)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            currentCoroutineContext().ensureActive()
            if (data != null && data.isNotEmpty()) publish(key, data)
        }
    }
}
