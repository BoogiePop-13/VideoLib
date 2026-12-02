package com.local.videolib.player

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.local.videolib.data.PrefsStore
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.components.PillMenuOverlayHost
import com.local.videolib.ui.theme.VideoLibTheme
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerPictureInPictureButtonTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()

    @Test fun manualButtonRemainsUsableWithAutomaticEntryDisabled() {
        val activity = compose.activity
        activity.getSharedPreferences("video_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("pip_enabled", false).apply()
        assertFalse(PrefsStore(activity).autoPipEnabled)
        var requests = 0

        compose.setContent {
            VideoLibTheme {
                PillMenuOverlayHost {
                    PlayerControls(
                        hazeState = rememberHazeState(),
                        title = "视频", position = 0, duration = 60_000, ticks = emptyList(),
                        scrubbing = false, preview = null, playing = false, ended = false, locked = false,
                        speed = 1f, resizeMode = 0,
                        onPlayPause = {}, onScrub = {}, onScrubFinished = {}, onSpeed = {}, onResize = {},
                        onAudio = {}, onPip = { requests++ }, onRotate = {}, onLock = {},
                        onDetails = {}, onTimeline = {}, onTracks = {}, onPopupVisible = {},
                    )
                }
            }
        }

        compose.onNodeWithContentDescription("小窗播放").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, requests) }
    }
}
