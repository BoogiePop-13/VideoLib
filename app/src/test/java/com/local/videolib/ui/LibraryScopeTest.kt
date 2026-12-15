package com.local.videolib.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.local.videolib.data.LibraryProjectionBuilder
import com.local.videolib.data.LibraryProjectionInput
import com.local.videolib.data.VideoItem
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryScopeTest {
    private val state = SavedStateHandle()
    private val store = ViewModelStore()
    private val vm = LibraryViewModel(RuntimeEnvironment.getApplication(), state).also { store.put("library", it) }
    private val builder = LibraryProjectionBuilder()
    private fun row(id: Long, volume: String = "external_primary", folder: Long = 1) =
        VideoItem(id, "content://media/$volume/video/media/$id", "VID_$id.mp4",
            6000, 2048, folder, "Camera", id * 1000, "DCIM/Camera/", volume)

    @After fun clear() = store.clear()

    @Test fun selectingOneVolumeCannotIncludeAnotherVolumeWithTheSameRowNumber() {
        val primary = row(7)
        val other = row(7, "sdcard", 2)
        vm.applyProjection(builder.build(LibraryProjectionInput(listOf(primary, other))))
        vm.toggle(other)
        assertEquals(listOf(other), vm.selectedVideos())
        assertFalse(vm.allVideosSelected)
        vm.toggleSelectAll()
        assertEquals(2, vm.selection.size)
        vm.clearSelection()
        vm.toggle(other)
        vm.applyProjection(builder.build(LibraryProjectionInput(listOf(primary))))
        assertTrue(vm.selectedVideos().isEmpty())
    }

    @Test fun aFolderNameDoesNotFilterItsFiles() {
        val rows = (1L..6L).map { row(it) }
        vm.applyProjection(builder.build(LibraryProjectionInput(rows, folderQuery = "Camera")))
        val folder = vm.filteredFolders.single()
        assertEquals(6, folder.count)
        vm.openFolder(folder)
        assertEquals(6, vm.visibleVideos.size)
    }

    @Test fun eachSearchHasItsOwnTextVisibilityAndLifecycle() {
        val rows = (1L..6L).map { row(it) }
        val base = LibraryProjectionInput(rows, query = "VID_1", folderQuery = "Camera")
        vm.searchFor(0).update("VID_1")
        vm.searchFor(1).update("Camera")
        vm.applyProjection(builder.build(base))
        vm.openFolder(vm.filteredFolders.single())
        assertFalse(vm.searchFor(1).active)
        assertEquals(6, vm.visibleVideos.size)
        vm.searchFor(1).update("VID_3")
        val inside = builder.build(base.copy(insideQuery = "VID_3", openFolderId = 1))
        vm.applyProjection(inside)
        assertEquals("VID_3.mp4", vm.visibleVideos.single().name)
        val restored = LibraryViewModel(RuntimeEnvironment.getApplication(), state).also { store.put("restore", it) }
        restored.applyProjection(inside)
        assertTrue(restored.searchFor(1).active)
        assertEquals("VID_3", restored.searchFor(1).query)
        restored.closeFolder()
        assertEquals("Camera", restored.searchFor(1).query)
        assertEquals("VID_1", restored.searchFor(0).query)
        assertEquals("VID_1.mp4", restored.visibleVideos.single().name)
        restored.searchFor(1).close()
        assertFalse(restored.searchFor(1).active)
        assertTrue(restored.searchFor(0).active)
    }

    @Test fun fullRangeIsReachableInEveryView() {
        for (count in listOf(119, 120, 121, 1000, 10000)) {
            vm.applyProjection(builder.build(LibraryProjectionInput((1L..count.toLong()).map { row(it) })))
            assertEquals(count, vm.visibleVideos.size)
            vm.openFolder(vm.filteredFolders.single())
            assertEquals(count, vm.visibleVideos.size)
            assertEquals(count, vm.allVisibleVideos.size)
            vm.closeFolder()
        }
    }
}
