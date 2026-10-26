package com.local.videolib.player

import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton

@androidx.annotation.OptIn(UnstableApi::class)
internal object PlaybackNotification {
    // SystemUI supplies the central play/pause toggle and keeps its state in sync.
    // https://developer.android.com/media/media3/session/control-playback#media_button_preferences
    fun buttons(): List<CommandButton> = listOf(
        CommandButton.Builder(CommandButton.ICON_SKIP_BACK_10)
            .setPlayerCommand(Player.COMMAND_SEEK_BACK)
            .setDisplayName("快退 10 秒")
            .setSlots(CommandButton.SLOT_BACK)
            .build(),
        CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_10)
            .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
            .setDisplayName("快进 10 秒")
            .setSlots(CommandButton.SLOT_FORWARD)
            .build(),
    )

    fun commands(available: Player.Commands): Player.Commands = available.buildUpon()
        .remove(Player.COMMAND_SEEK_TO_PREVIOUS)
        .remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        .remove(Player.COMMAND_SEEK_TO_NEXT)
        .remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        .build()
}
