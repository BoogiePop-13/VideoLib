package com.local.videolib.player

import android.app.Activity
import android.os.Looper
import android.view.WindowManager
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import java.lang.reflect.Proxy
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackWindowTest {
    @Test fun screenTimeoutReturnsWhenPlaybackIsNoLongerVisibleOrPlaying() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val window = controller.get().window
            val awake = PlaybackWindow(window)
            fun kept() = window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
            for (state in listOf(Player.STATE_READY, Player.STATE_ENDED, Player.STATE_IDLE)) {
                awake.update(true, true, true, Player.STATE_READY, false)
                assertTrue(kept())
                awake.update(true, false, false, state, false)
                assertFalse(kept())
            }
            awake.update(true, true, true, Player.STATE_READY, false)
            awake.update(false, true, true, Player.STATE_READY, false)
            assertFalse(kept())
            awake.update(true, false, true, Player.STATE_BUFFERING, true)
            assertFalse(kept())
        }
    }

    @Test fun stalledBufferingDoesNotKeepTheScreenOnForeverOrInterruptResumedVideo() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val window = controller.get().window
            val awake = PlaybackWindow(window)
            fun kept() = window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
            val main = shadowOf(Looper.getMainLooper())
            awake.update(true, false, true, Player.STATE_BUFFERING, false)
            assertTrue(kept())
            main.idleFor(Duration.ofSeconds(10))
            awake.update(true, false, true, Player.STATE_BUFFERING, false)
            main.idleFor(Duration.ofSeconds(6))
            assertFalse(kept())
            awake.update(true, true, true, Player.STATE_READY, false)
            awake.update(true, false, true, Player.STATE_BUFFERING, false)
            awake.update(true, true, true, Player.STATE_READY, false)
            main.idleFor(Duration.ofSeconds(16))
            assertTrue(kept())
            awake.clear()
            assertFalse(kept())
        }
    }

    @Test fun manualRetryPreparesAnIdlePlayerAndReplaySeeksOnlyWhenEnded() {
        for ((state, expected) in mapOf(
            Player.STATE_IDLE to listOf("prepare", "play"),
            Player.STATE_ENDED to listOf("seekTo", "play"),
            Player.STATE_READY to listOf("play")
        )) {
            val calls = mutableListOf<String>()
            val player = Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, args ->
                if (method.name == "getPlaybackState") state else {
                    if (method.name == "seekTo") assertEquals(0L, args.single())
                    calls.add(method.name)
                    null
                }
            } as Player
            player.resumeVideo()
            assertEquals(expected, calls)
        }
    }

    @Test fun missingFilesAndPermissionsGetSpecificGuidance() {
        val denied = playbackProblem(PlaybackException.ERROR_CODE_IO_NO_PERMISSION)
        val missing = playbackProblem(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)
        val unsupported = playbackProblem(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED)
        assertNotEquals(denied.message, missing.message)
        assertFalse(unsupported.retryable)
        assertTrue(playbackProblem(PlaybackException.ERROR_CODE_IO_UNSPECIFIED).retryable)
    }
}
