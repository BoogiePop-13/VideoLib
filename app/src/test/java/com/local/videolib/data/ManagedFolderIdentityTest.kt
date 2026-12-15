package com.local.videolib.data

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ManagedFolderIdentityTest {
    private val app = RuntimeEnvironment.getApplication()
    private val hidden = HiddenFolderStore(app)
    private val folders = ManagedFolderStore(app)
    private val primary = "external_primary"

    @Test fun aLegacyHiddenIdWithoutAFolderIsNeverReused() {
        hidden.save(setOf(Long.MIN_VALUE))
        val folder = folders.add(primary, "Movies/Fresh/", emptySet())
        assertNotEquals(Long.MIN_VALUE, folder.id)
        assertEquals(setOf(Long.MIN_VALUE), hidden.load())
    }

    @Test fun completeRenameKeepsIdentityAndHiddenFlag() {
        val old = folders.add(primary, "Movies/Secret/", emptySet())
        hidden.save(setOf(old.id))
        val renamed = folders.recordTransfer(old.id, primary, "Movies/Renamed/", emptySet(), sourceVacated = true)
        assertEquals(old.id, renamed.id)
        assertEquals(setOf(renamed.id), hidden.load())
        assertEquals(listOf(renamed), folders.load())
    }

    @Test fun aPartialMoveKeepsBothLocationsHiddenUntilTheLastItemMoves() {
        val old = folders.add(primary, "Movies/Old/", emptySet())
        hidden.save(setOf(old.id))
        val target = folders.recordTransfer(old.id, primary, "Movies/Target/", emptySet(), sourceVacated = false)
        assertEquals(setOf(old.id, target.id), hidden.load())
        assertEquals(2, folders.load().size)
        folders.recordTransfer(old.id, primary, "Movies/Target/", emptySet(), sourceVacated = true)
        assertEquals(listOf(target), folders.load())
        assertEquals(setOf(target.id), hidden.load())
    }

    @Test fun deletedHiddenFolderCannotHideANewFolderEvenAfterReopening() {
        val old = folders.add(primary, "Movies/Old/", emptySet())
        hidden.save(setOf(old.id))
        folders.remove(setOf(old.id))
        val fresh = ManagedFolderStore(app).add(primary, "Movies/New/", emptySet())
        assertNotEquals(old.id, fresh.id)
        assertTrue(hidden.load().isEmpty())
        val visible = LibraryProjectionBuilder().build(LibraryProjectionInput(
            emptyList(), folders.load(), hiddenIds = hidden.load()))
        assertEquals("New", visible.folders.single().name)
    }
}
