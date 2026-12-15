package com.local.videolib.data

import android.content.Context
import com.local.videolib.player.PlaybackMemoryStore
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackIdentityTest {
    private val app = RuntimeEnvironment.getApplication()
    private val positions = app.getSharedPreferences("video_prefs", Context.MODE_PRIVATE)
    private val memory = app.getSharedPreferences("playback_memory", Context.MODE_PRIVATE)
    private val prefs = PrefsStore(app)
    private val primary = VideoItem(7, "content://media/external_primary/video/media/7", "a.mp4",
        100000, 50, 1, "Camera", 1)
    private val second = primary.copy(volumeName = "sdcard", uriString = "content://media/sdcard/video/media/7")

    @Test fun singleMatchMigratesHistoryAndKeepsNewerPreferences() {
        positions.edit().putLong("pos_7", 20000).apply()
        val store = PlaybackMemoryStore(memory)
        store.add("7", 18000)
        store.saveSpeed("7", 1.5f)
        store.saveSpeed(primary.uriString, 2f)
        store.saveSubtitleDelay("7", 900)
        migratePlaybackHistory(app, listOf(primary), fullAccess = true)
        assertEquals(20000L, prefs.resumePosition(primary.uriString))
        assertEquals(18000L, store.bookmarks(primary.uriString).single().positionMs)
        assertEquals(900, store.subtitleDelay(primary.uriString))
        assertEquals(2f, store.preference(primary.uriString).speed)
        prefs.clearResumePosition(primary.uriString)
        migratePlaybackHistory(app, listOf(primary), fullAccess = true)
        assertEquals(0L, prefs.resumePosition(primary.uriString))
    }

    @Test fun partialAccessCannotClaimALegacyEntry() {
        positions.edit().putLong("pos_7", 20000).apply()
        migratePlaybackHistory(app, listOf(primary), fullAccess = false)
        assertTrue(prefs.allResumePositions().isEmpty())
        assertEquals(20000L, positions.getLong("pos_7", 0))
        migratePlaybackHistory(app, listOf(second), fullAccess = true)
        assertEquals(20000L, prefs.resumePosition(second.uriString))
    }

    @Test fun ambiguousHistoryStaysUnassignedEvenWhenTheCardIsLaterRemoved() {
        positions.edit().putLong("pos_7", 20000).apply()
        memory.edit().putFloat("speed:7", 1.5f).apply()
        migratePlaybackHistory(app, listOf(primary, second), fullAccess = true)
        migratePlaybackHistory(app, listOf(primary), fullAccess = true)
        assertTrue(prefs.allResumePositions().isEmpty())
        assertTrue(positions.contains("pos_7"))
        assertTrue(memory.contains("speed:7"))
        assertEquals(1f, PlaybackMemoryStore(memory).preference(primary.uriString).speed)
    }

    @Test fun legacyHistoryFromAnUnmountedCardIsRecoveredOnlyWhenVisible() {
        positions.edit().putLong("pos_7", 30000).putLong("pos_10", 21000).apply()
        memory.edit().putInt("fit:7", 3).apply()
        val other = primary.copy(id = 10, uriString = primary.uriString.dropLast(1) + "10")
        migratePlaybackHistory(app, listOf(other), fullAccess = true)
        prefs.clearResumePosition(other.uriString)
        migratePlaybackHistory(app, listOf(other, second), fullAccess = true)
        assertEquals(30000, prefs.resumePosition(second.uriString))
        assertEquals(0, prefs.resumePosition(other.uriString))
        assertEquals(3, memory.getInt("fit:" + second.uriString, -1))
    }

    @Test fun resolvingAMissingRowCannotReassignAPreviouslyAmbiguousOne() {
        positions.edit().putLong("pos_7", 30000).putLong("pos_10", 21000).apply()
        migratePlaybackHistory(app, listOf(primary, second), fullAccess = true)
        val other = primary.copy(id = 10, uriString = primary.uriString.dropLast(1) + "10")
        migratePlaybackHistory(app, listOf(primary, other), fullAccess = true)
        assertEquals(mapOf(other.uriString to 21000L), prefs.allResumePositions())
        assertTrue(positions.contains("pos_7"))
    }

    @Test fun matchingRowNumbersHaveIndependentPositionsAndCacheEntries() {
        prefs.saveResumePosition(primary.uriString, 10000)
        prefs.saveResumePosition(second.uriString, 13000)
        assertEquals(mapOf(primary.uriString to 10000L, second.uriString to 13000L), prefs.allResumePositions())
        assertNotEquals(thumbnailKey(primary, 500), thumbnailKey(second, 500))
        prefs.clearResumePosition(second.uriString)
        assertEquals(10000L, prefs.resumePosition(primary.uriString))
    }
}
