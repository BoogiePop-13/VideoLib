package com.local.videolib.player

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import java.lang.reflect.Proxy
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackStartupRecoveryTest {
    private val main get() = shadowOf(Looper.getMainLooper())
    private val startup = PlaybackStartupRecovery()
    private var id = "content://media/video/17"
    private var state = Player.STATE_BUFFERING
    private var wantsPlayback = true
    private var canPrepare = true
    private var error: PlaybackException? = null
    private var prepares = 0
    private val player: Player = Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { proxy, method, args ->
        when (method.name) {
            "getCurrentMediaItem" -> MediaItem.Builder().setMediaId(id).build()
            "getPlaybackState" -> state
            "getPlayerError" -> error
            "getPlayWhenReady" -> wantsPlayback
            "isCommandAvailable" -> canPrepare && args.single() == Player.COMMAND_PREPARE
            "prepare" -> {
                prepares++
                state = Player.STATE_BUFFERING
                error = null
                startup.update(proxy as Player)
                null
            }
            else -> error("Unexpected call ${method.name}. Recovery must not play, seek or replace media.")
        }
    } as Player

    private fun open() {
        state = Player.STATE_BUFFERING
        wantsPlayback = true
        canPrepare = true
        error = null
        startup.begin(id)
        startup.update(player)
    }

    private fun fail(code: Int = PlaybackException.ERROR_CODE_DECODER_INIT_FAILED) {
        state = Player.STATE_IDLE
        error = PlaybackException("simulated", null, code)
        startup.update(player)
    }

    private fun finishWaiting() = main.idleFor(Duration.ofSeconds(1))

    @Test fun transientStartupFailureRetriesOnceEvenWithRepeatedMetadataUpdates() {
        open()
        fail()
        repeat(5) { startup.update(player) }
        assertTrue(startup.retryPending)
        main.idleFor(Duration.ofMillis(50))
        assertEquals(0, prepares)
        finishWaiting()
        assertEquals(1, prepares)
        assertFalse(startup.retryPending)
        assertNull(error)
        fail()
        assertFalse(startup.retryPending)
        finishWaiting()
        assertEquals(1, prepares)
        assertNotNull(error)
    }

    @Test fun knownReadAndResourceFailuresCanRecoverOnANewOpen() {
        val codes = listOf(PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            PlaybackException.ERROR_CODE_TIMEOUT)
        codes.forEach { code ->
            open()
            fail(code)
            finishWaiting()
        }
        assertEquals(codes.size, prepares)
    }

    @Test fun missingDeniedMalformedAndUnsupportedMediaRemainImmediatelyActionable() {
        for (code in listOf(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK)) {
            open()
            fail(code)
            assertFalse(startup.retryPending)
            finishWaiting()
        }
        assertEquals(0, prepares)
    }

    @Test fun readyPlaybackAndSubsequentBufferingAreNotStartup() {
        open()
        state = Player.STATE_READY
        startup.update(player)
        state = Player.STATE_BUFFERING
        startup.update(player)
        fail()
        assertFalse(startup.retryPending)
        finishWaiting()
        assertEquals(0, prepares)
    }

    @Test fun leavingOrChangingVideoCannotRetryTheOldRequest() {
        open()
        fail()
        startup.cancel()
        assertFalse(startup.retryPending)
        finishWaiting()
        open()
        fail()
        id = "content://media/video/18"
        finishWaiting()
        assertFalse(startup.retryPending)
        open()
        fail()
        startup.begin("content://media/video/19")
        finishWaiting()
        assertEquals(0, prepares)
    }

    @Test fun pauseManualReloadAndLostCommandsWinOverThePendingCallback() {
        open()
        fail()
        wantsPlayback = false
        startup.update(player)
        wantsPlayback = true
        finishWaiting()
        open()
        fail()
        state = Player.STATE_BUFFERING
        error = null
        startup.update(player)
        fail()
        finishWaiting()
        open()
        fail()
        canPrepare = false
        finishWaiting()
        assertFalse(startup.retryPending)
        assertEquals(0, prepares)
    }

    @Test fun oldSessionErrorsDoNotConsumeTheNewVideosSingleAttempt() {
        val nextId = "content://media/video/18"
        startup.begin(nextId)
        fail()
        assertFalse(startup.retryPending)
        id = nextId
        fail(PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        finishWaiting()
        assertEquals(1, prepares)
    }

    @Test fun initialIdleSnapshotBeforeTheStartCommandDoesNotLoseRecovery() {
        startup.begin(id)
        state = Player.STATE_IDLE
        wantsPlayback = false
        startup.update(player)
        wantsPlayback = true
        fail()
        finishWaiting()
        assertEquals(1, prepares)
    }

    @Test fun errorChangingToPermissionDeniedCancelsTheAttemptImmediately() {
        open()
        fail()
        assertTrue(startup.retryPending)
        fail(PlaybackException.ERROR_CODE_IO_NO_PERMISSION)
        assertFalse(startup.retryPending)
        finishWaiting()
        assertEquals(0, prepares)
    }

    @Test fun notificationResumeAndUnarmedSessionsDoNotRetry() {
        fail()
        finishWaiting()
        assertFalse(startup.retryPending)
        assertEquals(0, prepares)
    }
}
