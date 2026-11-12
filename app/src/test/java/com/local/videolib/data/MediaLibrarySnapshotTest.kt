package com.local.videolib.data

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MediaLibrarySnapshotTest {
    private fun video(id: Long, volume: String = "primary", name: String = "Clip $id") =
        VideoItem(id, "content://media/$volume/video/media/$id", name, 1000, 100, 1, "Camera", id,
            volumeName = volume)

    private class Source : MediaLibrarySource {
        data class Row(val video: VideoItem, val generation: Long)
        data class Query(val volume: String, val after: Long?, val ids: Set<Long>?)
        val rows = linkedMapOf<String, List<Row>>()
        val stamps = mutableMapOf<String, MediaLibraryStamp?>()
        val queries = mutableListOf<Query>()
        var visible: Set<Long>? = null
        var failure: Exception? = null
        var afterQuery: (() -> Unit)? = null
        override suspend fun volumes() = rows.keys.toSet()
        override suspend fun stamp(volume: String) = stamps[volume]
        override suspend fun videos(volume: String, afterGeneration: Long?, ids: Set<Long>?): List<VideoItem> {
            queries += Query(volume, afterGeneration, ids)
            failure?.let { failure = null; throw it }
            val result = rows.getValue(volume).filter {
                (visible == null || it.video.id in visible!!) &&
                    (afterGeneration == null || it.generation > afterGeneration) &&
                    (ids == null || it.video.id in ids)
            }.map { it.video }
            afterQuery?.also { afterQuery = null }?.invoke()
            return result
        }
        override suspend fun ids(volume: String) = rows.getValue(volume).map { it.video.id }
            .filter { visible == null || it in visible!! }.toSet()
    }

    @Test fun `changing one video only reloads its metadata and unchanged refresh reuses list`() = runBlocking {
        val source = Source().apply {
            rows["primary"] = (1L..20_000L).map { Source.Row(video(it), 1) }
            stamps["primary"] = MediaLibraryStamp("db1", 1)
        }
        val library = MediaLibrarySnapshot(source)
        val initial = library.refresh()
        assertSame(initial, library.refresh())
        val changed = video(2, name = "Renamed")
        source.rows["primary"] = source.rows.getValue("primary").map {
            if (it.video.id == 2L) Source.Row(changed, 2) else it
        }
        source.stamps["primary"] = MediaLibraryStamp("db1", 2)
        source.queries.clear()
        val updated = library.refresh()
        assertEquals(20_000, updated.size)
        assertEquals(changed, updated.single { it.id == 2L })
        assertEquals(listOf(Source.Query("primary", 1, null)), source.queries)
        assertSame(initial.single { it.id == 3L }, updated.single { it.id == 3L })
    }

    @Test fun `deleted or trashed videos disappear even when generation does not advance`() = runBlocking {
        val source = Source().apply {
            rows["primary"] = listOf(Source.Row(video(1), 1), Source.Row(video(2), 1))
            stamps["primary"] = MediaLibraryStamp("db1", 1)
        }
        val library = MediaLibrarySnapshot(source)
        library.refresh()
        source.rows["primary"] = listOf(Source.Row(video(2), 1))
        assertEquals(listOf(2L), library.refresh().map { it.id })
    }

    @Test fun `expanded partial permission loads newly visible old generations in bounded batches`() = runBlocking {
        val source = Source().apply {
            rows["primary"] = (1L..1201L).map { Source.Row(video(it), 1) }
            stamps["primary"] = MediaLibraryStamp("db1", 10)
            visible = setOf(1L)
        }
        val library = MediaLibrarySnapshot(source)
        assertEquals(1, library.refresh().size)
        source.visible = null
        source.queries.clear()
        assertEquals(1201, library.refresh().size)
        val batches = source.queries.mapNotNull { it.ids }
        assertEquals(3, batches.size)
        assertTrue(batches.all { it.size <= 500 })
        source.visible = setOf(2L)
        assertEquals(listOf(2L), library.refresh().map { it.id })
    }

    @Test fun `database version reset and generation rollback both force a full scan`() = runBlocking {
        val source = Source().apply {
            rows["primary"] = listOf(Source.Row(video(1), 10))
            stamps["primary"] = MediaLibraryStamp("db1", 10)
        }
        val library = MediaLibrarySnapshot(source)
        library.refresh()
        source.rows["primary"] = listOf(Source.Row(video(2), 1))
        source.stamps["primary"] = MediaLibraryStamp("db2", 1)
        assertEquals(listOf(2L), library.refresh().map { it.id })
        assertNull(source.queries.last().after)
        source.rows["primary"] = listOf(Source.Row(video(3), 0))
        source.stamps["primary"] = MediaLibraryStamp("db2", 0)
        assertEquals(listOf(3L), library.refresh().map { it.id })
        assertNull(source.queries.last().after)
    }

    @Test fun `volumes with the same row id remain distinct and an unmounted volume is removed`() = runBlocking {
        val source = Source().apply {
            for (volume in listOf("primary", "sdcard")) {
                rows[volume] = listOf(Source.Row(video(1, volume), 1))
                stamps[volume] = MediaLibraryStamp("db-$volume", 1)
            }
        }
        val library = MediaLibrarySnapshot(source)
        assertEquals(setOf("primary", "sdcard"), library.refresh().map { it.volumeName }.toSet())
        source.rows.remove("sdcard")
        assertEquals(listOf("primary"), library.refresh().map { it.volumeName })
    }

    @Test fun `checkpoint from before query does not skip concurrent metadata changes`() = runBlocking {
        val source = Source().apply {
            rows["primary"] = listOf(Source.Row(video(1), 1))
            stamps["primary"] = MediaLibraryStamp("db1", 1)
        }
        val library = MediaLibrarySnapshot(source)
        library.refresh()
        source.rows["primary"] = listOf(Source.Row(video(1), 2))
        source.stamps["primary"] = MediaLibraryStamp("db1", 2)
        source.afterQuery = {
            source.rows["primary"] = listOf(Source.Row(video(1, name = "Concurrent"), 3))
            source.stamps["primary"] = MediaLibraryStamp("db1", 3)
        }
        library.refresh()
        assertEquals("Concurrent", library.refresh().single().name)
        assertEquals(2L, source.queries.last().after)
    }

    @Test fun `version changing during a query is reread before publishing`() = runBlocking {
        val source = Source().apply {
            rows["primary"] = listOf(Source.Row(video(1), 1))
            stamps["primary"] = MediaLibraryStamp("db1", 1)
            afterQuery = {
                rows["primary"] = listOf(Source.Row(video(2), 1))
                stamps["primary"] = MediaLibraryStamp("db2", 1)
            }
        }
        assertEquals(listOf(2L), MediaLibrarySnapshot(source).refresh().map { it.id })
        assertEquals(2, source.queries.size)
    }

    @Test fun `failed and cancelled reads leave the old checkpoint available for retry`() = runBlocking {
        val source = Source().apply {
            rows["primary"] = listOf(Source.Row(video(1), 1))
            stamps["primary"] = MediaLibraryStamp("db1", 1)
        }
        val library = MediaLibrarySnapshot(source)
        val initial = library.refresh()
        for (failure in listOf(IOException("provider unavailable"), CancellationException("cancelled"))) {
            source.stamps["primary"] = MediaLibraryStamp("db1", 2)
            source.rows["primary"] = listOf(Source.Row(video(1, name = "Changed"), 2))
            source.failure = failure
            assertTrue(runCatching { library.refresh() }.isFailure)
            source.rows["primary"] = listOf(Source.Row(video(1), 1))
            source.stamps["primary"] = MediaLibraryStamp("db1", 1)
            assertSame(initial, library.refresh())
        }
    }

    @Test fun `providers without generation support fall back to complete refreshes`() = runBlocking {
        val source = Source().apply { rows["primary"] = listOf(Source.Row(video(1), 1)) }
        val library = MediaLibrarySnapshot(source)
        library.refresh()
        source.rows["primary"] = listOf(Source.Row(video(2), 1))
        assertEquals(listOf(2L), library.refresh().map { it.id })
        assertTrue(source.queries.all { it.after == null })
    }
}
