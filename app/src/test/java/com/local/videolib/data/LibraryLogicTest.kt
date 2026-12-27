package com.local.videolib.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryLogicTest {

    private val hiddenBucket = 90L

    private fun video(
        id: Long,
        name: String,
        bucketId: Long = 1L,
        bucketName: String = "Camera",
        size: Long = 1_000L,
        duration: Long = 10_000L,
        date: Long = 1_000L,
    ) = VideoItem(
        id = id,
        uriString = "content://media/video/$id",
        name = name,
        durationMs = duration,
        sizeBytes = size,
        bucketId = bucketId,
        bucketName = bucketName,
        dateModified = date,
    )

    @Test
    fun managedFoldersPreserveVisibilityCountsAndCoverWhenMerged() {
        val managed = listOf(
            ManagedFolder(-1, "external_primary", "Movies/旅行/"),
            ManagedFolder(-2, "external_primary", "Movies/空目录/"),
            ManagedFolder(-3, "external_primary", "Movies/隐藏空目录/"),
        )
        val videos = listOf(
            video(1, "一.mp4", -1, "旅行", date = 100),
            video(2, "二.mp4", -1, "旅行", date = 200),
            video(3, "三.mp4", hiddenBucket, "隐藏目录"),
        )
        val hidden = setOf(-3L, hiddenBucket)
        val visible = LibraryLogic.folders(videos, false, hidden, managed)
        assertEquals(listOf(-1L, -2L), visible.map { it.id })
        assertEquals(2, visible.first().count)
        assertEquals(2L, visible.first().cover?.id)
        assertEquals(0, visible.last().count)
        assertEquals("Movies/空目录/", visible.last().relativePath)
        assertEquals(4, LibraryLogic.folders(videos, true, hidden, managed).size)
        assertTrue(LibraryLogic.folders(videos, false, hidden + -1L, managed).none { it.id == -1L })
    }

    private val sample = listOf(
        video(1, "b.mp4", size = 300, duration = 30, date = 100),
        video(2, "A.mp4", size = 100, duration = 10, date = 300),
        video(3, "c.mp4", size = 200, duration = 20, date = 200),
        video(4, "hidden.mp4", bucketId = hiddenBucket, bucketName = "Private", date = 400),
    )

    @Test
    fun `sort by date desc`() {
        val ids = LibraryLogic.sort(sample, SortOption.DATE_DESC).map { it.id }
        assertEquals(listOf(4L, 2L, 3L, 1L), ids)
    }

    @Test
    fun `sort by name asc is case insensitive`() {
        val names = LibraryLogic.sort(sample, SortOption.NAME_ASC).map { it.name }
        assertEquals(listOf("A.mp4", "b.mp4", "c.mp4", "hidden.mp4"), names)
    }

    @Test
    fun `sort by size desc`() {
        assertEquals(listOf(4L, 1L, 3L, 2L), LibraryLogic.sort(sample, SortOption.SIZE_DESC).map { it.id })
    }

    @Test
    fun `sort by duration desc`() {
        // 4 号用的是默认时长 10_000ms，排第一；其余 30/20/10 依次递减
        assertEquals(listOf(4L, 1L, 3L, 2L), LibraryLogic.sort(sample, SortOption.DURATION_DESC).map { it.id })
    }

    @Test
    fun `filter by query`() {
        val result = LibraryLogic.filter(sample, null, showHidden = true, hiddenIds = emptySet(), query = "B.MP4")
        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun `hidden folders are excluded unless showHidden`() {
        val visible = LibraryLogic.filter(
            videos = sample,
            folderId = null,
            showHidden = false,
            hiddenIds = setOf(hiddenBucket),
            query = "",
        )
        assertTrue(visible.none { it.bucketId == hiddenBucket })
        assertEquals(3, visible.size)

        val all = LibraryLogic.filter(
            videos = sample,
            folderId = null,
            showHidden = true,
            hiddenIds = setOf(hiddenBucket),
            query = "",
        )
        assertEquals(4, all.size)
    }

    @Test
    fun `filter by folder keeps only that bucket`() {
        val result = LibraryLogic.filter(sample, hiddenBucket, showHidden = false, hiddenIds = emptySet(), query = "")
        assertEquals(listOf(4L), result.map { it.id })
    }

    @Test
    fun `filter by folder id`() {
        val result = LibraryLogic.filter(sample, hiddenBucket, showHidden = true, hiddenIds = emptySet(), query = "")
        assertEquals(listOf(4L), result.map { it.id })
    }

    @Test
    fun `group folders uses newest video as cover`() {
        val folders = LibraryLogic.folders(sample, showHidden = true, hiddenIds = emptySet())
        assertEquals(2, folders.size)

        val privateFolder = folders.first { it.id == hiddenBucket }
        assertEquals("Private", privateFolder.name)
        assertEquals(1, privateFolder.count)
        assertEquals(4L, privateFolder.cover?.id)

        val camera = folders.first { it.id == 1L }
        assertEquals(3, camera.count)
        assertEquals(2L, camera.cover?.id) // date = 300 最大
    }

    @Test
    fun `folders are sorted by name and can be searched`() {
        val folders = LibraryLogic.folders(sample, showHidden = true, hiddenIds = emptySet())
        assertEquals(listOf("Camera", "Private"), folders.map { it.name })

        val matched = LibraryLogic.foldersMatching(folders, "cam")
        assertEquals(listOf("Camera"), matched.map { it.name })
    }
}
