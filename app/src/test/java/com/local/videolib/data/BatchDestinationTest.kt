package com.local.videolib.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore.MediaColumns
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatchDestinationTest {
    private val provider = MemoryMediaProvider()
    private lateinit var manager: MediaFileManager
    private val destination = "Movies/Review/"

    @Before fun registerProvider() {
        val app = RuntimeEnvironment.getApplication()
        provider.attachInfo(app, ProviderInfo().apply { authority = "media" })
        ShadowContentResolver.registerProviderInternal("media", provider)
        manager = MediaFileManager(app)
    }

    private fun source(id: Long, name: String = "VID_$id.mp4", path: String = destination): TransferEntry {
        val item = VideoItem(id, "content://media/external_primary/video/media/$id", name,
            120000, 2048, id, "Camera", id * 1000, "DCIM/Camera$id/", "external_primary")
        provider.sources[id] = item
        return TransferEntry(item, item.volumeName, path)
    }

    private suspend fun move(entries: List<TransferEntry>): TransferReport {
        val batch = manager.newBatch()
        return TransferBatch(entries, copy = false).run { entry, _, committed ->
            batch.move(entry.video, entry.volume, entry.path, committed)
        }
    }

    @Test fun hundredMovesShareTheDestinationListing() = runBlocking {
        val existing = (1..100).map { "existing_$it.mp4" }
        provider.files(destination).addAll(existing)
        val entries = (1L..100L).map { source(it) }
        val result = move(entries)
        assertEquals(entries, result.completed)
        assertEquals((existing + entries.map { it.video.name }).toSet(), provider.files(destination))
        println("MOVE_BATCH completed=${result.completed.size} directoryReads=${provider.fullReads} names=${provider.fullRows} checks=${provider.preciseReads}")
        assertEquals(100, provider.preciseReads)
        assertTrue("Full directory reads: ${provider.fullReads}, rows: ${provider.fullRows}",
            provider.fullReads <= 2)
    }

    @Test fun anUnavailableDestinationListingMustNotBeTreatedAsEmpty() = runBlocking {
        provider.noDirectory = true
        val entry = source(1)
        assertEquals(listOf(entry), move(listOf(entry)).retryEntries)
        assertTrue(provider.files(destination).isEmpty())
    }

    @Test fun collisionsAreCaseInsensitiveAndScopedToEachDirectory() = runBlocking {
        val other = "Movies/Other/"
        provider.files(destination).add("CLIP.MP4")
        val entries = listOf(source(1, "clip.mp4"), source(2, "clip.mp4"), source(3, "clip.mp4", other))
        assertEquals(entries, move(entries).completed)
        assertEquals(setOf("CLIP.MP4", "clip (1).mp4", "clip (2).mp4"), provider.files(destination))
        assertEquals(setOf("clip.mp4"), provider.files(other))
    }

    @Test fun fileAddedByAnotherAppBetweenMovesIsPreserved() = runBlocking {
        provider.afterFirstMove = { provider.files(destination).add("late.mp4") }
        val entries = listOf(source(1, "first.mp4"), source(2, "late.mp4"))
        assertEquals(entries, move(entries).completed)
        assertEquals(setOf("first.mp4", "late.mp4", "late (1).mp4"), provider.files(destination))
    }

    @Test fun sourceChangedAfterAuthorizationIsSkippedAndRemainsRetryable() = runBlocking {
        val changed = source(1)
        val valid = source(2)
        provider.sources[1L] = changed.video.copy(sizeBytes = changed.video.sizeBytes + 1)
        val report = move(listOf(changed, valid))
        assertEquals(listOf(valid), report.completed)
        assertEquals(listOf(changed), report.retryEntries)
        assertEquals(setOf(valid.video.name), provider.files(destination))
    }

    private class MemoryMediaProvider : ContentProvider() {
        val sources = mutableMapOf<Long, VideoItem>()
        private val directories = mutableMapOf<String, MutableSet<String>>()
        fun files(path: String) = directories.getOrPut(path) { mutableSetOf() }
        var preciseReads = 0
        var fullReads = 0
        var noDirectory = false
        var fullRows = 0
        var afterFirstMove: (() -> Unit)? = null

        override fun onCreate() = true
        override fun getType(uri: Uri) = "video/mp4"
        override fun insert(uri: Uri, values: ContentValues?): Uri? = error("Unexpected insert")
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = error("Unexpected delete")

        override fun query(
            uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?,
        ): Cursor? {
            val id = uri.lastPathSegment?.toLongOrNull()
            // 模拟目录不可访问时直接返回，不创建调用方无法关闭的游标。
            if (id == null && noDirectory) return null
            val cursor = MatrixCursor(requireNotNull(projection))
            if (id != null) {
                val item = sources[id] ?: return cursor
                cursor.addRow(projection.map { column ->
                    when (column) {
                        MediaColumns.DISPLAY_NAME -> item.name
                        MediaColumns.RELATIVE_PATH -> item.relativePath
                        MediaColumns.SIZE -> item.sizeBytes
                        else -> error("Unexpected source column $column")
                    }
                })
                return cursor
            }

            val args = requireNotNull(selectionArgs)
            val path = args.single { it.endsWith('/') }
            val names = files(path)
            // An indexed check for a candidate file does not enumerate all directory entries.
            val matches = if (selection?.contains(MediaColumns.DISPLAY_NAME, ignoreCase = true) == true) {
                preciseReads++
                val candidate = args.single { it != path }
                names.filter { it.equals(candidate, ignoreCase = true) }
            } else {
                fullReads++
                fullRows += names.size
                names
            }
            matches.forEach { cursor.addRow(arrayOf(it)) }
            return cursor
        }

        override fun update(
            uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?,
        ): Int {
            val target = requireNotNull(values)
            val directory = files(target.getAsString(MediaColumns.RELATIVE_PATH))
            val name = target.getAsString(MediaColumns.DISPLAY_NAME)
            assertTrue("Would overwrite $name", directory.none { it.equals(name, ignoreCase = true) })
            directory.add(name)
            afterFirstMove?.invoke()
            afterFirstMove = null
            return 1
        }
    }
}
