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
        var allowPip = true
        var throwOnEntry = false
        var alreadyInPip = false
        var requests = 0
        var lastParams: PictureInPictureParams? = null

        override fun isInPictureInPictureMode() = alreadyInPip
        override fun enterPictureInPictureMode(params: PictureInPictureParams): Boolean {
            requests++
            lastParams = params
            if (throwOnEntry) throw IllegalStateException("PiP unavailable")
            return allowPip
        }

        override fun moveTaskToBack(nonRoot: Boolean): Boolean =
            error("PiP must not trigger a second task transition")
    }

    private lateinit var controller: ActivityController<TestActivity>
    private val activity get() = controller.get()
    private lateinit var entry: PlayerPipEntry
    private val params = PictureInPictureParams.Builder().build()

    @Before fun start() {
        controller = Robolectric.buildActivity(TestActivity::class.java).setup()
        entry = PlayerPipEntry(activity)
    }

    @After fun destroy() {
        controller.pause().stop().destroy()
    }

    @Test fun entersDirectlyOnCurrentWindowWithoutDismissingTheTask() {
        assertTrue(entry.enter(params))
        assertTrue(entry.miniMode)
        entry.onModeChanged(true)
        assertEquals(1, activity.requests)
        assertTrue(params === activity.lastParams)
        assertFalse(activity.isFinishing)
    }

    @Test fun controlsStayHiddenThroughoutTheTransition() {
        assertTrue(entry.enter(params))
        assertTrue(entry.miniMode)
        entry.onModeChanged(true)
        assertTrue(entry.miniMode)
        entry.onModeChanged(false)
        assertFalse(entry.miniMode)
    }

    @Test fun tapsWhileEntryIsPendingDoNotStartAnotherTransition() {
        assertTrue(entry.enter(params))
        assertFalse(entry.enter(params))
        assertEquals(1, activity.requests)
    }

    @Test fun deniedEntryLeavesFullscreenControlsAvailable() {
        activity.allowPip = false
        assertFalse(entry.enter(params))
        assertFalse(entry.miniMode)
        assertFalse(activity.isFinishing)
    }

    @Test fun rejectedEntryCanBeRetried() {
        activity.throwOnEntry = true
        assertFalse(entry.enter(params))
        assertFalse(entry.miniMode)
        activity.throwOnEntry = false
        assertTrue(entry.enter(params))
        assertEquals(2, activity.requests)
    }

    @Test fun restoredPlayerCanEnterAgain() {
        assertTrue(entry.enter(params))
        entry.onModeChanged(true)
        entry.onModeChanged(false)
        assertTrue(entry.enter(params))
        assertEquals(2, activity.requests)
    }

    @Test fun systemOwnedPipDoesNotRequestAnotherWindow() {
        activity.alreadyInPip = true
        assertFalse(entry.enter(params))
        assertEquals(0, activity.requests)
    }

    @Test fun finishingPlayerIsNotPinned() {
        activity.finish()
        assertFalse(entry.enter(params))
        assertEquals(0, activity.requests)
    }
}
