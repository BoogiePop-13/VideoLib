package com.local.videolib.data

import org.junit.Assert.*
import org.junit.Test

class MediaPathsTest {
    @Test fun `reject path traversal hidden and empty folder names`() {
        listOf("", " ", ".", "..", "../x", "a/b", "a\\b", ".nomedia", "x\u0000").forEach {
            assertTrue(it, runCatching { MediaPaths.folderName(it) }.isFailure)
        }
        assertEquals("旅行", MediaPaths.folderName(" 旅行 "))
    }

    @Test fun `rename retains original video extension`() {
        assertEquals("旅行.mp4", MediaPaths.videoName("旅行", "old.mp4"))
        assertEquals("旅行.MP4", MediaPaths.videoName("旅行.MP4", "old.mp4"))
        assertTrue(runCatching { MediaPaths.videoName("旅行.txt", "old.mp4") }.isFailure)
    }

    @Test fun renameValidatesTheFinalNameBeforeRequestingWriteAccess() {
        val stem = "a".repeat(96)
        val valid = MediaPaths.videoName(stem, "原名.mp4")
        assertEquals("$stem.mp4", valid)
        assertEquals(valid, MediaPaths.videoName(valid, "原名.mp4"))
        assertThrows(IllegalArgumentException::class.java) {
            MediaPaths.videoName("a".repeat(97), "原名.mp4")
        }
    }

    @Test fun renameAppendsOnlyOneExtensionSeparator() {
        assertEquals("旅行.mp4", MediaPaths.videoName("旅行.", "原名.mp4"))
        assertEquals("旅行.mp4", MediaPaths.videoName("旅行.mp4.", "原名.mp4"))
        assertThrows(IllegalArgumentException::class.java) {
            MediaPaths.videoName("旅行.txt.", "原名.mp4")
        }
        assertEquals("旅行.第二天.MP4", MediaPaths.videoName("旅行.第二天.MP4", "原名.mp4"))
    }

    @Test fun `folder destination stays under supported public media roots`() {
        assertEquals("Movies/旅行/", MediaPaths.child("Movies/", "旅行"))
        listOf("../", "/Movies/", "Android/data/", "Movies/../", "Movies/.secret/").forEach {
            assertTrue(it, runCatching { MediaPaths.path(it) }.isFailure)
        }
    }

    @Test fun `collision names are case insensitive and keep extension`() {
        assertEquals("clip (2).mp4", MediaPaths.availableName("clip.mp4", setOf("CLIP.MP4", "clip (1).mp4")))
    }

    @Test fun `managed empty folders merge without duplicating populated folders`() {
        val managed = listOf(ManagedFolder(Long.MIN_VALUE, "external_primary", "Movies/旅行/"))
        val empty = LibraryLogic.folders(emptyList(), true, emptySet(), managed)
        assertEquals(1, empty.size)
        assertNull(empty.single().cover)
        val video = VideoItem(1, "u", "a.mp4", 1, 1, 4, "旅行", 1,
            relativePath = "Movies/旅行/", volumeName = "external_primary")
        val mapped = LibraryLogic.withManagedFolders(listOf(video), managed)
        val populated = LibraryLogic.folders(mapped, true, emptySet(), managed)
        assertEquals(1, populated.size)
        assertEquals(Long.MIN_VALUE, populated.single().id)
        assertEquals(1, populated.single().count)
        assertEquals(1L, populated.single().cover?.id)
        assertTrue(LibraryLogic.folders(mapped, false, setOf(Long.MIN_VALUE), managed).isEmpty())
    }

    @Test fun `new folder ids avoid real bucket ids including negative ids`() {
        assertEquals(Long.MIN_VALUE + 2, MediaPaths.nextFolderId(setOf(Long.MIN_VALUE, Long.MIN_VALUE + 1, -1)))
    }
}
