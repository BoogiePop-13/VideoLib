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

    @Test fun selectionAndEditModeStayTogetherWhenTheScreenRebindsOrTheDirectoryDisappears() {
        val item = row(12)
        vm.applyProjection(builder.build(LibraryProjectionInput(listOf(item))))
        val folder = vm.filteredFolders.single()
        vm.edit.startFolder(folder.id)
        assertTrue(vm.edit.folderSelecting)
        vm.clearSelection()
        vm.openFolder(folder)
        vm.toggle(item)
        assertTrue(vm.edit.videoSelecting)
        assertFalse(vm.edit.folderSelecting)
        vm.toggle(item)
        assertTrue(vm.edit.videoSelecting)
        vm.toggle(item)
        vm.applyProjection(builder.build(LibraryProjectionInput(emptyList())))
        assertNull(vm.currentFolder)
        assertFalse(vm.edit.videoSelecting)
        assertTrue(vm.selection.isEmpty())
    }

    @Test fun aNewTaskAfterOpeningAFolderStartsOnFoldersWithoutReopeningTheDirectory() {
        val input = LibraryProjectionInput(listOf(row(23)))
        vm.applyProjection(builder.build(input))
        vm.openFolder(vm.filteredFolders.single())
        val reopened = LibraryViewModel(RuntimeEnvironment.getApplication(), SavedStateHandle())
        store.put("reopened", reopened)
        reopened.applyProjection(builder.build(input))
        assertEquals(1, reopened.initialLibraryTab)
        assertNull(reopened.currentFolder)
    }

    @Test fun aRemovedFolderCannotReselectItselfWhenItsContentsReappear() {
        val input = LibraryProjectionInput(listOf(row(23)))
        vm.applyProjection(builder.build(input))
        vm.edit.startFolder(1L)
        vm.applyProjection(builder.build(input.copy(videos = emptyList())))
        vm.applyProjection(builder.build(input))
        assertTrue(vm.edit.folderSelection.isEmpty())
        vm.clearSelection()
        assertFalse(vm.edit.folderSelecting)
    }

    @Test fun hidingManyFoldersWritesOnceWithoutDroppingEarlierChoices() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("hidden_folders", android.content.Context.MODE_PRIVATE)
        val updates = mutableListOf<String>()
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key -> updates += key.orEmpty() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        try {
            val input = LibraryProjectionInput((1L..100L).map { row(it, folder = it) })
            vm.applyProjection(builder.build(input))
            vm.setFoldersHidden(vm.filteredFolders.take(1), true)
            vm.setFoldersHidden(vm.filteredFolders.drop(1), true)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals(2, updates.size)
            assertEquals((1L..100L).toSet(), vm.hiddenIds)
            vm.setFoldersHidden(vm.filteredFolders.drop(1), false)
            assertEquals(setOf(vm.filteredFolders.first().id), vm.hiddenIds)
        } finally { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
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
