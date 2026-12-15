package com.local.videolib.player

import android.os.Handler
import android.os.Looper
import android.view.Window
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
import androidx.media3.common.Player

/** Bound to the Activity, never to the lifetime of the background media session. */
internal class PlaybackWindow(private val window: Window) {
    private enum class Mode { SYSTEM, VIDEO, BUFFERING }
    private val handler = Handler(Looper.getMainLooper())
    private var mode = Mode.SYSTEM
    private val expire = Runnable { window.clearFlags(FLAG_KEEP_SCREEN_ON) }

    fun update(visible: Boolean, playing: Boolean, playWhenReady: Boolean, state: Int, failed: Boolean) {
        val next = when {
            !visible || failed -> Mode.SYSTEM
            playing -> Mode.VIDEO
            state == Player.STATE_BUFFERING && playWhenReady -> Mode.BUFFERING
            else -> Mode.SYSTEM
        }
        if (next == mode) return
        handler.removeCallbacks(expire)
        mode = next
        if (mode == Mode.SYSTEM) window.clearFlags(FLAG_KEEP_SCREEN_ON)
        else window.addFlags(FLAG_KEEP_SCREEN_ON)
        // Do not extend this deadline on unrelated player events.
        if (mode == Mode.BUFFERING) handler.postDelayed(expire, 15_000L)
    }

    fun clear() = update(false, false, false, Player.STATE_IDLE, false)
}

internal fun Player.resumeVideo() {
    when (playbackState) {
        Player.STATE_IDLE -> prepare()
        Player.STATE_ENDED -> seekTo(0L)
        Player.STATE_READY, Player.STATE_BUFFERING -> Unit
    }
    play()
}
