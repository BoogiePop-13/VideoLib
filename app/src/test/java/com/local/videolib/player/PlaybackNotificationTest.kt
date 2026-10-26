package com.local.videolib.player

import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import org.junit.Assert.*
import org.junit.Test

@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackNotificationTest {
    @Test fun `notification requests ten second rewind and forward with the system play toggle between them`() {
        val buttons = PlaybackNotification.buttons()
        assertEquals(listOf(Player.COMMAND_SEEK_BACK, Player.COMMAND_SEEK_FORWARD), buttons.map { it.playerCommand })
        assertEquals(listOf(CommandButton.ICON_SKIP_BACK_10, CommandButton.ICON_SKIP_FORWARD_10), buttons.map { it.icon })
        assertTrue(buttons[0].slots.contains(CommandButton.SLOT_BACK))
        assertTrue(buttons[1].slots.contains(CommandButton.SLOT_FORWARD))
        assertTrue(buttons.all { it.canExecuteAction() && it.sessionCommand == null })
    }
}
