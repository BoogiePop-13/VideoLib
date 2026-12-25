package com.local.videolib.ui

import com.local.videolib.data.VideoItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoDateGroupsTest {
    @Test fun prefersTheCaptureDateAndKeepsTheCurrentOrderWithinEachLocalDay() {
        val older = "2026-12-24T14:00:00Z"
        val beforeMidnight = "2026-12-24T14:30:00Z"
        val nextDay = "2026-12-24T16:30:00Z"
        val entries = listOf(
            video(1, taken = beforeMidnight, added = nextDay),
            video(2, added = nextDay, modified = older),
            video(3, modified = older),
            video(4),
            video(5, taken = older),
        )
        val groups = VideoDateGroups(entries, ZoneOffset.ofHours(8))
        assertEquals(listOf(LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 24), null),
            groups.sections.map { it.key })
        assertEquals(listOf(listOf(2L), listOf(1L, 3L, 5L), listOf(4L)),
            groups.sections.map { section -> section.value.map { it.id } })
        assertEquals(listOf(4, 2, 5, 8, 6), entries.map { groups.videoIndices[it.uriString] })
    }

    private fun video(id: Long, taken: String? = null, added: String? = null, modified: String? = null) = VideoItem(
        id, "content://video/$id", "$id.mp4", 1000L, 100L, 1L, "相机", millis(modified),
        dateTaken = millis(taken), dateAdded = millis(added),
    )

    private fun millis(instant: String?) = instant?.let { Instant.parse(it).toEpochMilli() } ?: 0L
}
