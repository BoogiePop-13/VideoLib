package com.local.videolib.player

import android.app.Activity
import android.app.PictureInPictureParams
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** PiP shrinks the existing player window. It never navigates or moves a task. */
internal class PlayerPipEntry(private val player: Activity) {
    var miniMode by mutableStateOf(false)
        private set

    fun enter(params: PictureInPictureParams): Boolean {
        if (miniMode || player.isInPictureInPictureMode || player.isFinishing || player.isDestroyed) return false
        miniMode = true
        return runCatching { player.enterPictureInPictureMode(params) }.getOrDefault(false).also {
            if (!it) miniMode = false
        }
    }

    fun onModeChanged(inPip: Boolean) {
        miniMode = inPip
    }
}
