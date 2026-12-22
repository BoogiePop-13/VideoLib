package com.local.videolib.player

import android.app.Activity
import android.app.PictureInPictureParams
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerPipEntryTest {
    class TestActivity : Activity() {
        var task = 41
        var root = false
        var taskAfterEntry = 42
        var allowPip = true
        var mayMoveBack = true
        var backgrounds = 0
        override fun getTaskId() = task
        override fun isTaskRoot() = root

        override fun enterPictureInPictureMode(params: PictureInPictureParams): Boolean {
            if (allowPip) task = taskAfterEntry
            return allowPip
        }

        override fun moveTaskToBack(nonRoot: Boolean): Boolean {
            assertFalse("Only the library root may be moved", nonRoot)
            backgrounds++
            return mayMoveBack
        }
    }

    private lateinit var libraryController: ActivityController<TestActivity>
    private lateinit var playerController: ActivityController<TestActivity>
    private val library get() = libraryController.get()
    private val player get() = playerController.get()
    private lateinit var entry: PlayerPipEntry
    private val params = PictureInPictureParams.Builder().build()

    @Before fun start() {
        libraryController = Robolectric.buildActivity(TestActivity::class.java).setup()
        library.root = true
        PlayerPipEntry.attachLibrary(library)
        playerController = Robolectric.buildActivity(TestActivity::class.java).setup()
        entry = PlayerPipEntry(player)
    }

    @After fun destroy() {
        PlayerPipEntry.detachLibrary(library)
        playerController.pause().stop().destroy()
        libraryController.pause().stop().destroy()
    }

    @Test fun manualPipMovesOnlyTheOriginalLibraryTaskOnce() {
        assertTrue(entry.enter(params, manual = true))
        assertEquals(1, library.backgrounds)
        entry.onTransitionToPip()
        entry.onModeChanged(true)
        assertEquals(1, library.backgrounds)
        assertEquals(0, player.backgrounds)
        assertFalse(library.isFinishing)
        assertFalse(player.isFinishing)
    }

    @Test fun waitsForPlayerToSeparateWhenSystemDefersPip() {
        player.taskAfterEntry = library.task
        assertTrue(entry.enter(params, manual = true))
        entry.onTransitionToPip()
        assertEquals(0, library.backgrounds)
        player.task = 42
        entry.onModeChanged(true)
        assertEquals(1, library.backgrounds)
        assertEquals(0, player.backgrounds)
    }

    @Test fun transitionCanHandOffBeforeTheFinalModeCallback() {
        player.taskAfterEntry = library.task
        assertTrue(entry.enter(params, manual = true))
        player.task = 42
        entry.onTransitionToPip()
        assertEquals(1, library.backgrounds)
        entry.onModeChanged(true)
        assertEquals(1, library.backgrounds)
    }

    @Test fun temporarilyBlockedMoveCanRetryOnceTheWindowIsReady() {
        library.mayMoveBack = false
        assertTrue(entry.enter(params, manual = true))
        assertEquals(1, library.backgrounds)
        library.mayMoveBack = true
        entry.onTransitionToPip()
        entry.onModeChanged(true)
        assertEquals(2, library.backgrounds)
        assertEquals(0, player.backgrounds)
    }

    @Test fun reopeningLibraryAfterPipDoesNotReplayARequest() {
        PlayerPipEntry.detachLibrary(library)
        assertTrue(entry.enter(params, manual = true))
        entry.onModeChanged(true)
        PlayerPipEntry.attachLibrary(library)
        entry.onTransitionToPip()
        entry.onModeChanged(false)
        assertEquals(0, library.backgrounds)
    }

    @Test fun playerLaunchedAsItsOwnTaskHasNoLibraryToBackground() {
        player.root = true
        assertTrue(entry.enter(params, manual = true))
        entry.onModeChanged(true)
        assertEquals(0, library.backgrounds)
        assertEquals(0, player.backgrounds)
    }

    @Test fun automaticEntryNeverMovesTheLibrary() {
        assertTrue(entry.enter(params, manual = false))
        entry.onTransitionToPip()
        entry.onModeChanged(true)
        assertEquals(0, library.backgrounds)
        assertEquals(0, player.backgrounds)
    }

    @Test fun deniedEntryLeavesPlayerAndLibraryInPlace() {
        player.allowPip = false
        assertFalse(entry.enter(params, manual = true))
        player.task = 42
        entry.onModeChanged(true)
        assertEquals(0, library.backgrounds)
        assertEquals(0, player.backgrounds)
    }

    @Test fun cancelledEntryCannotMoveLibraryOnLaterCallbacks() {
        player.taskAfterEntry = 41
        assertTrue(entry.enter(params, manual = true))
        entry.onModeChanged(false)
        player.task = 42
        entry.onModeChanged(true)
        assertEquals(0, library.backgrounds)
    }

    @Test fun neverMovesAnUnrelatedOrSharedTask() {
        library.task = 99
        assertTrue(entry.enter(params, manual = true))
        entry.onModeChanged(true)
        assertEquals(0, library.backgrounds)
        library.task = 42
        library.root = false
        player.taskAfterEntry = 43
        assertTrue(entry.enter(params, manual = true))
        entry.onModeChanged(true)
        assertEquals(0, library.backgrounds)
    }

    @Test fun neverMovesTheTaskIfThePlayerRemainsInIt() {
        player.taskAfterEntry = 41
        assertTrue(entry.enter(params, manual = true))
        entry.onModeChanged(true)
        player.task = 42
        entry.onTransitionToPip()
        assertEquals(0, library.backgrounds)
        assertEquals(0, player.backgrounds)
    }
}
