package com.local.videolib.player

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player

/** One foreground library open can consume at most one retry, before the first READY. */
internal class PlaybackStartupRecovery {
    private val handler = Handler(Looper.getMainLooper())
    private var openingId: String? = null
    private var pending by mutableStateOf<Runnable?>(null)
    val retryPending: Boolean get() = pending != null

    fun begin(mediaId: String) {
        cancel()
        openingId = mediaId
    }

    fun cancel() {
        pending?.let(handler::removeCallbacks)
        pending = null
        openingId = null
    }

    fun update(player: Player) {
        val id = openingId ?: return
        // A freshly connected controller can still describe the previous video.
        if (player.currentMediaItem?.mediaId != id) {
            if (retryPending) cancel()
            return
        }
        val code = player.playerError?.errorCode
        if (code == null) {
            // The session may publish the new item in IDLE before its play request.
            val state = player.playbackState
            if (retryPending || state == Player.STATE_READY || state == Player.STATE_ENDED ||
                (state == Player.STATE_BUFFERING && !player.playWhenReady)) {
                cancel()
            }
            return
        }
        if (!isTransientStartupError(code) || !canRetry(player)) {
            cancel()
            return
        }
        if (retryPending) return
        val retry = Runnable {
            // Consume the attempt before prepare(), which can synchronously notify listeners.
            cancel()
            if (player.currentMediaItem?.mediaId == id && player.playerError?.errorCode == code && canRetry(player)) {
                player.prepare()
            }
        }
        pending = retry
        // Give the failed codec or data source a moment to release its resources.
        handler.postDelayed(retry, 250L)
    }

    private fun canRetry(player: Player) = player.playWhenReady && player.playbackState == Player.STATE_IDLE &&
        player.isCommandAvailable(Player.COMMAND_PREPARE)
}

private fun isTransientStartupError(code: Int) = when (code) {
    PlaybackException.ERROR_CODE_TIMEOUT,
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED -> true
    else -> false
}
