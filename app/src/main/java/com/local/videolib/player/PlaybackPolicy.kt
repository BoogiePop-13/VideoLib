package com.local.videolib.player

import com.local.videolib.data.BackgroundPlaybackOptions

internal enum class BackgroundAction { PAUSE, AUDIO, PICTURE_IN_PICTURE }
internal enum class PlaybackExitReason { RETURN, HOME, SCREEN_OFF }

internal object PlaybackPolicy {
    fun onLeave(
        playWhenReady: Boolean,
        options: BackgroundPlaybackOptions,
        reason: PlaybackExitReason,
        audioOnly: Boolean,
        autoPipEnabled: Boolean,
    ): BackgroundAction = when {
        !playWhenReady -> BackgroundAction.PAUSE
        mayContinueHidden(options, reason, audioOnly) -> BackgroundAction.AUDIO
        reason == PlaybackExitReason.HOME && autoPipEnabled -> BackgroundAction.PICTURE_IN_PICTURE
        else -> BackgroundAction.PAUSE
    }

    fun mayContinueHidden(options: BackgroundPlaybackOptions, reason: PlaybackExitReason, audioOnly: Boolean): Boolean =
        audioOnly || options.enabled && when (reason) {
            PlaybackExitReason.RETURN -> options.continueOnReturn
            PlaybackExitReason.HOME -> options.continueOnHome
            PlaybackExitReason.SCREEN_OFF -> options.continueOnScreenOff
        }

    fun resolveExitReason(pendingReason: PlaybackExitReason, interactive: Boolean): PlaybackExitReason =
        if (interactive) pendingReason else PlaybackExitReason.SCREEN_OFF

    fun videoEnabled(visible: Boolean, audioOnly: Boolean): Boolean = visible && !audioOnly
}
