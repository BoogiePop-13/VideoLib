package com.local.videolib.player

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.theme.VideoLibTheme
import java.time.Duration
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Exercise Media3's real session/controller boundary without opening any personal media. */
@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackStartupSessionTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()

    private class Source(val id: String, initiallyEmpty: Boolean = false) : SimpleBasePlayer(Looper.getMainLooper()) {
        var preparations = 0
        private val empty = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllReadOnlyCommands()
                .add(Player.COMMAND_PREPARE).add(Player.COMMAND_PLAY_PAUSE).build())
            .build()
        private val loading = empty.buildUpon()
            .setPlaylist(listOf(MediaItemData.Builder(id)
                .setMediaItem(MediaItem.Builder().setMediaId(id).build())
                .setDurationUs(90_000_000L).setIsSeekable(true).build()))
            .setCurrentMediaItemIndex(0)
            .setContentPositionMs(21_000L)
            .setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(Player.STATE_BUFFERING)
            .build()

        private var snapshot = if (initiallyEmpty) empty else loading
        override fun getState(): State = snapshot

        fun open() {
            snapshot = loading
            invalidateState()
        }

        fun fail() {
            snapshot = snapshot.buildUpon().setPlaybackState(Player.STATE_IDLE)
                .setPlayerError(PlaybackException("simulated", null, PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
                .build()
            invalidateState()
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            snapshot = snapshot.buildUpon().setPlayWhenReady(playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST).build()
            return Futures.immediateVoidFuture()
        }

        override fun handlePrepare(): ListenableFuture<*> {
            preparations++
            snapshot = snapshot.buildUpon().setPlayerError(null).setPlaybackState(Player.STATE_BUFFERING).build()
            return Futures.immediateVoidFuture()
        }
    }

    @Test fun playerScreenHidesTheFirstFailureThenAllowsManualReload() {
        val source = Source("content://media/video/17")
        val startup = PlaybackStartupRecovery()
        source.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = startup.update(player)
        })
        startup.begin(source.id)
        compose.setContent {
            VideoLibTheme {
                PlayerScreen(player = source, retryPending = startup.retryPending, initialSpeed = 1f,
                    longPressSpeedEnabled = false, seekPreviewEnabled = false, fineScrubbingEnabled = false,
                    onControlsVisibilityChanged = {}, onSpeedChanged = {}, onRotate = {}, onExit = {}, onEnterPip = {},
                    onImportSubtitle = {}, onSubtitleDelay = { _, _ -> })
            }
        }
        compose.runOnIdle { source.fail() }
        compose.onNodeWithText("重新加载").assertDoesNotExist()
        compose.runOnIdle {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            assertEquals(1, source.preparations)
            source.fail()
        }
        compose.onNodeWithText("返回").assertIsDisplayed()
        compose.onNodeWithText("重新加载").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(2, source.preparations) }
        compose.onNodeWithText("重新加载").assertDoesNotExist()
    }

    @Test fun controllerRetriesAtTheSamePositionAndExposesTheSecondError() =
        verifySession(initiallyEmpty = false)

    @Test fun failureOnTheFirstControllerUpdateStillBindsTheRequestedVideo() =
        verifySession(initiallyEmpty = true)

    private fun verifySession(initiallyEmpty: Boolean) {
        val context = RuntimeEnvironment.getApplication()
        val source = Source("content://media/video/17", initiallyEmpty)
        val main = shadowOf(Looper.getMainLooper())
        val session = MediaSession.Builder(context, source).build()
        val future = MediaController.Builder(context, session.token).buildAsync()
        val startup = PlaybackStartupRecovery()
        try {
            main.idle()
            val controller = future.get(2, TimeUnit.SECONDS)
            var boundItem = controller.currentMediaItem?.mediaId
            controller.addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    boundItem = mediaItem?.mediaId
                }
                override fun onEvents(player: Player, events: Player.Events) {
                    assertSame(controller, player)
                    startup.update(player)
                }
            })
            startup.begin(source.id)
            if (initiallyEmpty) {
                assertNull(boundItem)
                source.open()
            }
            source.fail()
            main.idle()
            assertEquals(source.id, boundItem)
            assertTrue(startup.retryPending)
            main.idleFor(Duration.ofSeconds(1))
            assertFalse(startup.retryPending)
            assertEquals(1, source.preparations)
            assertEquals(source.id, controller.currentMediaItem?.mediaId)
            assertEquals(21_000L, controller.currentPosition)
            assertTrue(controller.playWhenReady)
            assertNull(controller.playerError)
            source.fail()
            main.idleFor(Duration.ofSeconds(1))
            assertEquals(1, source.preparations)
            assertFalse(startup.retryPending)
            assertEquals(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, controller.playerError?.errorCode)
        } finally {
            startup.cancel()
            MediaController.releaseFuture(future)
            session.release()
            main.idle()
        }
    }
}
