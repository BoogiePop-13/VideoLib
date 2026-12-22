package com.local.videolib.player

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.media3.common.Player
import java.lang.reflect.Proxy
import com.local.videolib.MainActivity
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryPlayerWindowTest {
    private val video = VideoItem(17, "content://media/external_primary/video/media/17", "Demo.mp4",
        60_000, 4096, 3, "Video", 1000)

    @Test fun libraryPlaybackDoesNotPutAnotherActivityOnTopOfTheList() {
        val controller = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).create()
        try {
            val library = controller.get()
            PrefsStore(library).useSamsungVideoPlayer = false
            PlayerActivity.start(library, video)
            assertNull("The list must not be a separate activity underneath PiP",
                shadowOf(library).nextStartedActivity)
        } finally {
            controller.destroy()
        }
    }

    @Test fun closingInlinePlaybackRestoresTheSameWindowAndItsDisplaySettings() {
        val controller = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).create()
        try {
            val library = controller.get()
            val original = library.requestedOrientation
            library.window.attributes = library.window.attributes.apply { screenBrightness = 0.75f }
            PlayerActivity.start(library, video)
            library.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            library.window.attributes = library.window.attributes.apply { screenBrightness = 0.2f }
            library.leavePlayer()
            assertFalse(library.isFinishing)
            assertEquals(original, library.requestedOrientation)
            assertEquals(0.75f, library.window.attributes.screenBrightness, 0f)
            assertNull(shadowOf(library).nextStartedActivity)
        } finally {
            controller.destroy()
        }
    }

    @Test fun notificationReturnsToTheRightHostWithoutTrustingLauncherExtras() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val libraryReturn = PlaybackReturn.intent(app, libraryWindow = true)
        val externalReturn = PlaybackReturn.intent(app, libraryWindow = false)
        assertTrue(PlaybackReturn.isLibraryResume(app, libraryReturn))
        assertFalse(PlaybackReturn.isLibraryResume(app, externalReturn))
        assertEquals(ComponentName(app, PlayerActivity::class.java), externalReturn.component)
        val alias = app.packageManager.getActivityInfo(requireNotNull(libraryReturn.component), 0)
        assertFalse(alias.exported)
        assertEquals(MainActivity::class.java.name, alias.targetActivity)
        assertTrue(libraryReturn.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
        assertFalse(PlaybackReturn.isLibraryResume(app, Intent(app, MainActivity::class.java)
            .setAction(PlaybackService.ACTION_RESUME).putExtra("extra_uri", video.uriString)))
    }

    @Test fun launcherCannotInjectAnExternalVideoIntoPlayback() {
        val incoming = Intent(Intent.ACTION_VIEW).putExtra("extra_uri", video.uriString)
            .putExtra("extra_id", video.id).putExtra("extra_external", true)
        val controller = Robolectric.buildActivity(MainActivity::class.java, incoming).create()
        try {
            val saved = Bundle()
            controller.saveInstanceState(saved)
            assertFalse(saved.containsKey("player_request"))
        } finally {
            controller.destroy()
        }
    }

    @Test fun staleWindowCannotClearAnotherPipPlayersButtons() {
        val calls = mutableListOf<String>()
        fun player(): Player = Proxy.newProxyInstance(
            Player::class.java.classLoader, arrayOf(Player::class.java),
        ) { _, method, _ ->
            if (method.name == "isPlaying") true
            else { calls += method.name; null }
        } as Player
        val old = player()
        val active = player()
        PipActions.bind(old)
        PipActions.bind(active)
        PipActions.unbind(old)
        PipActions.dispatch(PipActions.ACTION_REWIND)
        PipActions.dispatch(PipActions.ACTION_TOGGLE)
        PipActions.dispatch(PipActions.ACTION_FORWARD)
        PipActions.unbind(active)
        PipActions.dispatch(PipActions.ACTION_TOGGLE)
        assertEquals(listOf("seekBack", "pause", "seekForward"), calls)
    }

    @Test fun externalPlaybackStillUsesItsOwnValidatedPlayerHost() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val intent = PlayerActivity.externalIntent(app, video.uri, video.name)
        val controller = Robolectric.buildActivity(PlayerActivity::class.java, intent).create()
        try {
            assertFalse(controller.get().isFinishing)
            assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertEquals(video.uri, intent.clipData?.getItemAt(0)?.uri)
            controller.get().leavePlayer()
            assertTrue(controller.get().isFinishing)
        } finally {
            controller.destroy()
        }
    }

    @Test fun libraryRequestSurvivesRecreationAndIsClearedOnBack() {
        val saved = Bundle()
        val first = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).create()
        try {
            PlayerActivity.start(first.get(), video)
            first.saveInstanceState(saved)
            assertTrue(saved.containsKey("player_request"))
        } finally {
            first.destroy()
        }
        val second = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).create(saved)
        try {
            second.get().leavePlayer()
            val afterBack = Bundle()
            second.saveInstanceState(afterBack)
            assertFalse(afterBack.containsKey("player_request"))
            assertFalse(second.get().isFinishing)
        } finally {
            second.destroy()
        }
    }

    @Test fun libraryWindowItselfSupportsPictureInPicture() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val info = app.packageManager.getActivityInfo(android.content.ComponentName(app, MainActivity::class.java), 0)
        assertTrue("The launcher window needs PiP support", info.flags and 0x00400000 != 0)
    }
}
