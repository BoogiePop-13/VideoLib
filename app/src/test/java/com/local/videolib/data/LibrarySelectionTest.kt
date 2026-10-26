package com.local.videolib.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LibrarySelectionTest {
    @Test
    fun `unrelated selected ids cannot make current search results fully selected`() {
        val selected = setOf(10L, 20L)
        val searchResults = setOf(30L, 40L)

        assertFalse(LibrarySelection.areAllSelected(selected, searchResults))
        assertEquals(searchResults, LibrarySelection.toggleAll(selected, searchResults))
    }

    @Test
    fun `select all covers every matching video beyond the loaded page`() {
        val allMatchingIds = (1L..300L).toSet()
        val firstPage = (1L..120L).toSet()

        assertFalse(LibrarySelection.areAllSelected(firstPage, allMatchingIds))
        assertEquals(allMatchingIds, LibrarySelection.toggleAll(firstPage, allMatchingIds))
    }

    @Test
    fun `folder search selects only matching folders`() {
        val cover = VideoItem(1L, "content://media/video/1", "a.mp4", 1000L, 100L, 1L, "Camera", 0L)
        val folders = listOf(
            FolderItem(1L, "Camera", 1, cover),
            FolderItem(2L, "Downloads", 1, cover),
            FolderItem(3L, "Camera exports", 1, cover),
        )
        val matchingIds = LibraryLogic.foldersMatching(folders, "camera").map { it.id }.toSet()

        assertEquals(setOf(1L, 3L), LibrarySelection.toggleAll(emptySet(), matchingIds))
    }

    @Test
    fun `all selected toggles off and an empty result is never fully selected`() {
        assertEquals(emptySet<Long>(), LibrarySelection.toggleAll(setOf(1L, 2L), setOf(1L, 2L)))
        assertFalse(LibrarySelection.areAllSelected(setOf(99L), emptySet()))
        assertEquals(emptySet<Long>(), LibrarySelection.toggleAll(setOf(99L), emptySet()))
    }
}
