package com.local.videolib.ui

import com.local.videolib.data.PrefsStore
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import android.os.Looper
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResumePositionIndexTest {
    private val prefs = PrefsStore(RuntimeEnvironment.getApplication())
    private val key = "content://media/external_primary/video/media/12"
    private fun deliver() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun writesDuringInitialReadOverrideTheOlderSnapshot() {
        val index = ResumePositionIndex(prefs)
        prefs.saveResumePosition(key, 12000)
        deliver()
        index.seed(mapOf(key to 9000L))
        assertEquals(12000L, index.values[key])
        prefs.saveResumePosition(key, 3000)
        deliver()
        assertNull(index.values[key])
        index.close()
    }

    @Test fun changesAndClearsArriveWithoutRefreshingTheLibrary() {
        val index = ResumePositionIndex(prefs)
        index.seed(emptyMap())
        prefs.saveResumePosition(key, 24000)
        prefs.saveResumePosition(key + "0", 8000)
        deliver()
        assertEquals(2, index.values.size)
        prefs.clearResumePosition(key)
        deliver()
        assertEquals(mapOf(key + "0" to 8000L), index.values)
        prefs.clearAllResumePositions()
        deliver()
        assertTrue(index.values.isEmpty())
        index.close()
        prefs.saveResumePosition(key, 30000)
        deliver()
        assertTrue(index.values.isEmpty())
    }
}
