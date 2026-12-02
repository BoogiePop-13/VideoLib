package com.local.videolib.player

import com.local.videolib.data.BackgroundPlaybackOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPolicyTest {
    private val enabled = BackgroundPlaybackOptions(enabled = true)

    @Test
    fun `existing background preference keeps all three scenarios by default`() {
        for (reason in PlaybackExitReason.entries) assertTrue(PlaybackPolicy.mayContinueHidden(enabled, reason, false))
    }

    @Test
    fun `disabled master does not allow any scenario`() {
        for (reason in PlaybackExitReason.entries) assertFalse(PlaybackPolicy.mayContinueHidden(BackgroundPlaybackOptions(), reason, false))
    }

    @Test
    fun `disabling side back does not disable home or screen off`() {
        val options = enabled.copy(continueOnReturn = false)
        assertFalse(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.RETURN, false))
        assertTrue(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.HOME, false))
        assertTrue(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.SCREEN_OFF, false))
    }

    @Test
    fun `disabling bottom home does not disable side back or screen off`() {
        val options = enabled.copy(continueOnHome = false)
        assertFalse(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.HOME, false))
        assertTrue(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.RETURN, false))
        assertTrue(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.SCREEN_OFF, false))
    }

    @Test
    fun `disabling screen off does not disable either navigation scenario`() {
        val options = enabled.copy(continueOnScreenOff = false)
        assertFalse(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.SCREEN_OFF, false))
        assertTrue(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.RETURN, false))
        assertTrue(PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.HOME, false))
    }

    @Test
    fun `each combination applies only its own switch`() {
        for (mask in 0..7) {
            val options = BackgroundPlaybackOptions(true, mask and 1 != 0, mask and 2 != 0, mask and 4 != 0)
            assertEquals(mask and 1 != 0, PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.RETURN, false))
            assertEquals(mask and 2 != 0, PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.HOME, false))
            assertEquals(mask and 4 != 0, PlaybackPolicy.mayContinueHidden(options, PlaybackExitReason.SCREEN_OFF, false))
        }
    }

    @Test
    fun `audio button still overrides background settings for the current session`() {
        val options = BackgroundPlaybackOptions(false, false, false, false)
        for (reason in PlaybackExitReason.entries) assertEquals(BackgroundAction.AUDIO, PlaybackPolicy.onLeave(true, options, reason, true, true))
    }

    @Test
    fun `enabled home audio takes priority over automatic pip`() {
        assertEquals(BackgroundAction.AUDIO, PlaybackPolicy.onLeave(true, enabled, PlaybackExitReason.HOME, false, true))
    }

    @Test
    fun `disabled home audio preserves automatic pip`() {
        assertEquals(BackgroundAction.PICTURE_IN_PICTURE, PlaybackPolicy.onLeave(true, enabled.copy(continueOnHome = false), PlaybackExitReason.HOME, false, true))
    }

    @Test
    fun `disabled automatic pip defers to the home audio preference`() {
        val reason = PlaybackExitReason.HOME
        assertEquals(BackgroundAction.PAUSE, PlaybackPolicy.onLeave(true, enabled.copy(continueOnHome = false), reason, false, autoPipEnabled = false))
        assertEquals(BackgroundAction.AUDIO, PlaybackPolicy.onLeave(true, enabled, reason, false, autoPipEnabled = false))
    }

    @Test
    fun `returning to previous page never starts automatic pip`() {
        assertEquals(BackgroundAction.PAUSE, PlaybackPolicy.onLeave(true, enabled.copy(continueOnReturn = false), PlaybackExitReason.RETURN, false, true))
    }

    @Test
    fun `screen off never starts automatic pip`() {
        assertEquals(BackgroundAction.PAUSE, PlaybackPolicy.onLeave(true, enabled.copy(continueOnScreenOff = false), PlaybackExitReason.SCREEN_OFF, false, true))
    }

    @Test
    fun `paused or ended content does not resume merely because visibility changes`() {
        for (reason in PlaybackExitReason.entries) assertEquals(BackgroundAction.PAUSE, PlaybackPolicy.onLeave(false, enabled, reason, true, true))
    }

    @Test
    fun `device sleeping takes priority over a pending home transition`() {
        assertEquals(PlaybackExitReason.SCREEN_OFF, PlaybackPolicy.resolveExitReason(PlaybackExitReason.HOME, false))
    }

    @Test
    fun `device sleeping takes priority over a pending return transition`() {
        assertEquals(PlaybackExitReason.SCREEN_OFF, PlaybackPolicy.resolveExitReason(PlaybackExitReason.RETURN, false))
    }

    @Test
    fun `interactive device preserves explicit navigation reason`() {
        assertEquals(PlaybackExitReason.RETURN, PlaybackPolicy.resolveExitReason(PlaybackExitReason.RETURN, true))
        assertEquals(PlaybackExitReason.HOME, PlaybackPolicy.resolveExitReason(PlaybackExitReason.HOME, true))
    }

    @Test
    fun `hidden playback does not decode video`() {
        assertFalse(PlaybackPolicy.videoEnabled(visible = false, audioOnly = false))
    }

    @Test
    fun `audio mode disables video before the activity stops`() {
        assertFalse(PlaybackPolicy.videoEnabled(visible = true, audioOnly = true))
    }

    @Test
    fun `returning to visible video restores the video track`() {
        assertTrue(PlaybackPolicy.videoEnabled(visible = true, audioOnly = false))
    }
}
