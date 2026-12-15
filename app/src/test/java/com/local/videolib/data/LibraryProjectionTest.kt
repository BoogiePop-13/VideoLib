package com.local.videolib.data

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LibraryProjectionTest {
    private fun sampleLibrary(count: Int) = (0 until count).shuffled(Random(321)).map { index ->
        VideoItem(index.toLong(), "content://media/external_primary/video/media/$index",
            "Clip ${index.toString().padStart(5, '0')}.mp4", 60_000L + index, 1_000L + index,
            index % 40L + 1L, "Folder ${index % 40}", index * 1000L)
    }

    @Test fun `large library search baseline preserves ordering and complete results`() {
        val videos = sampleLibrary(20_000)
        val queries = listOf("c", "cl", "cli", "clip", "clip 0")
        LibraryLogic.filterAndSort(videos, null, true, emptySet(), "clip", SortOption.NAME_ASC)
        val started = System.nanoTime()
        val results = queries.map { query ->
            LibraryLogic.filterAndSort(videos, null, true, emptySet(), query, SortOption.NAME_ASC)
        }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000.0
        println("LIBRARY_BASELINE rows=20000 searches=${queries.size} elapsed_ms=$elapsedMs")
        assertEquals(20_000, results.first().size)
        assertEquals((0L until 10_000L).toList(), results.last().map { it.id })

        var sortCount = 0
        val builder = LibraryProjectionBuilder { rows, sort -> sortCount++; LibraryLogic.sort(rows, sort) }
        val input = LibraryProjectionInput(videos, sort = SortOption.NAME_ASC)
        builder.build(input) // The initial library already has its sort order before typing.
        val optimizedStart = System.nanoTime()
        val optimized = queries.map { builder.build(input.copy(query = it)).allFilteredVideos }
        val optimizedMs = (System.nanoTime() - optimizedStart) / 1_000_000.0
        println("LIBRARY_OPTIMIZED rows=20000 searches=${queries.size} elapsed_ms=$optimizedMs sorts=$sortCount")
        assertEquals(results, optimized)
        assertEquals(1, sortCount)
    }

    @Test fun `background projection agrees with existing search sort hidden and empty folder rules`() {
        val raw = sampleLibrary(200)
        val managed = listOf(ManagedFolder(-1, "external_primary", "Movies/Empty/"))
        val builder = LibraryProjectionBuilder()
        for (sort in SortOption.entries) for (query in listOf("", " Clip 00 ", "folder 1", "missing")) {
            for (showHidden in listOf(false, true)) {
                val input = LibraryProjectionInput(raw, managed, showHidden, setOf(1, 2, -1), query, sort, folderQuery = query)
                val result = builder.build(input)
                val videos = LibraryLogic.withManagedFolders(raw, managed)
                val expected = LibraryLogic.filterAndSort(videos, null, showHidden, input.hiddenIds, query, sort)
                val folders = LibraryLogic.folders(videos, showHidden, input.hiddenIds, managed)
                assertEquals(expected, result.allFilteredVideos)
                assertEquals(expected.map { it.uriString }.toSet(), result.filteredVideoIds)
                assertEquals(folders, result.folders)
                assertEquals(LibraryLogic.foldersMatching(folders, query), result.filteredFolders)
                assertEquals(result.filteredFolders.map { it.id }.toSet(), result.filteredFolderIds)
                val contents = LibraryLogic.filterAndSort(videos, null, showHidden, input.hiddenIds, "", sort)
                for (id in (1L..40L)) {
                    assertEquals(contents.filter { it.bucketId == id }, result.filteredByFolder[id].orEmpty())
                    assertEquals(contents.filter { it.bucketId == id }.map { it.uriString }.toSet(),
                        result.filteredIdsByFolder[id].orEmpty())
                }
            }
        }
    }

    @Test fun `video search does not erase an open folder or shrink its count`() {
        val result = LibraryProjectionBuilder().build(LibraryProjectionInput(sampleLibrary(1000), query = "missing"))
        assertEquals(0, result.allFilteredVideos.size)
        assertEquals(25, result.foldersById.getValue(1).count)
        assertEquals(25, result.videosByFolder.getValue(1).size)
    }

    @Test fun `selection IDs include every filtered result beyond the first page`() {
        val result = LibraryProjectionBuilder().build(LibraryProjectionInput(sampleLibrary(1000)))
        assertEquals(1000, result.filteredVideoIds.size)
        assertEquals(sampleLibrary(1000).map { it.uriString }.toSet(), result.filteredVideoIds)
    }

    @Test fun `sort cache invalidates for changed rows order and managed folder metadata`() {
        var sorts = 0
        val builder = LibraryProjectionBuilder { rows, sort -> sorts++; LibraryLogic.sort(rows, sort) }
        val raw = sampleLibrary(10)
        val input = LibraryProjectionInput(raw)
        val first = builder.build(input)
        assertSame(first.videos, builder.build(input.copy(query = "clip")).videos)
        assertSame(first.allFilteredVideos, builder.build(input).allFilteredVideos)
        assertEquals(1, sorts)
        builder.build(input.copy(sort = SortOption.SIZE_DESC))
        assertEquals(2, sorts)
        val renamed = raw.map { if (it.id == 0L) it.copy(name = "New name") else it }
        val changed = builder.build(input.copy(videos = renamed))
        assertEquals("New name", changed.videos.single { it.id == 0L }.name)
        val folder = ManagedFolder(-2, "external_primary", "Movies/Renamed/")
        val moved = renamed.map { if (it.id == 0L) it.copy(relativePath = folder.relativePath) else it }
        val managed = builder.build(input.copy(videos = moved, managedFolders = listOf(folder)))
        assertEquals(-2L, managed.videos.single { it.id == 0L }.bucketId)
        assertEquals(1, managed.foldersById.getValue(-2).count)
        assertNotEquals(input, input.copy(videos = raw.toList()))
    }
}
