package com.local.videolib.player

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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

    fun load(key: String) {
        request?.cancel()
        request = scope.launch {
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
