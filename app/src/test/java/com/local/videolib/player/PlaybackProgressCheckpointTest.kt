package com.local.videolib.player

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class PlaybackProgressCheckpointTest {
    private val first = "content://media/external_primary/video/media/7"
    private val second = "content://media/sdcard/video/media/7"
    @Test fun `unchanged progress from repeated callbacks is written only once`() {
        val saved = mutableListOf<Pair<String, Long>>()
        val writer = PlaybackProgressCheckpoint({ id, position -> saved += id to position }, {})
        repeat(120) { writer.persist(first, 600_000, 60_000) }
        assertEquals(listOf(first to 60_000L), saved)
        println("PROGRESS_CHECKPOINT identical_requests=120 writes=${saved.size}")
    }

    @Test fun `playing and seeking in either direction preserve each new position`() {
        val saved = mutableListOf<Long>()
        val writer = PlaybackProgressCheckpoint({ _, position -> saved += position }, {})
        for (position in listOf(10_000L, 15_000L, 300_000L, 20_000L)) writer.persist(first, 600_000, position)
        assertEquals(listOf(10_000L, 15_000L, 300_000L, 20_000L), saved)
    }

    @Test fun `completion clears once and replay starts a new checkpoint`() {
        val cleared = mutableListOf<String>()
        val saved = mutableListOf<Long>()
        val writer = PlaybackProgressCheckpoint({ _, position -> saved += position }, { cleared += it })
        writer.persist(first, 600_000, 598_500)
        writer.persist(first, 600_000, 600_000, ended = true)
        writer.persist(first, 600_000, 10_000)
        assertEquals(listOf(first), cleared)
        assertEquals(listOf(10_000L), saved)
    }

    @Test fun `switching videos cannot suppress a checkpoint with the same time`() {
        val saved = mutableListOf<Pair<String, Long>>()
        val writer = PlaybackProgressCheckpoint({ id, position -> saved += id to position }, {})
        writer.persist(first, 600_000, 10_000)
        writer.persist(second, 600_000, 10_000)
        assertEquals(listOf(first to 10_000L, second to 10_000L), saved)
    }

    @Test fun `external or unknown media and unavailable duration do not write positions`() {
        val writer = PlaybackProgressCheckpoint({ _, _ -> fail("Unexpected write") }, { fail("Unexpected clear") })
        writer.persist(null, 600_000, 10_000)
        writer.persist("external:content://provider/7", 600_000, 10_000)
        writer.persist(first, 0, 0)
    }

    @Test fun `failed storage does not consume the checkpoint before retry`() {
        var failNext = true
        var writes = 0
        val writer = PlaybackProgressCheckpoint({ _, _ ->
            if (failNext) { failNext = false; throw IOException("temporary failure") }
            writes++
        }, {})
        assertTrue(runCatching { writer.persist(first, 600_000, 10_000) }.isFailure)
        writer.persist(first, 600_000, 10_000)
        assertEquals(1, writes)
    }
}
