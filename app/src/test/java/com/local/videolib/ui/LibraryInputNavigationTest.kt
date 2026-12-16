package com.local.videolib.ui

import android.app.Activity
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentDialog
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import com.local.videolib.data.FolderItem
import com.local.videolib.data.LibraryProjectionBuilder
import com.local.videolib.data.LibraryProjectionInput
import com.local.videolib.data.VideoItem
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.theme.VideoLibTheme
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryInputNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var manager: MediaManagementViewModel
    private lateinit var library: LibraryViewModel
    private val video = VideoItem(1L, "content://media/external_primary/video/media/1", "Demo.mp4",
        1_000L, 128L, 2L, "Camera", 1L, "DCIM/Camera/")
    private val folder = FolderItem(2L, "Camera", 1, video)

    @Before fun setup() {
        compose.runOnUiThread {
            val models = ViewModelProvider(compose.activity)
            manager = models[MediaManagementViewModel::class.java]
            library = models[LibraryViewModel::class.java]
            library.applyProjection(LibraryProjectionBuilder().build(LibraryProjectionInput(listOf(video))))
        }
    }

    @Test fun oneBackExitsVideoRenameAndLeavesTheVideoSelected() {
        compose.runOnIdle { library.toggle(video) }
        checkRenameBack(ManagementDialog.RenameVideo(video), "重命名视频")
        compose.runOnIdle {
            assertTrue(library.edit.videoSelecting)
            assertEquals(setOf(video.uriString), library.selection)
        }
    }

    @Test fun oneBackExitsFolderRenameAndLeavesTheFolderSelected() {
        compose.runOnIdle { library.edit.startFolder(folder.id) }
        checkRenameBack(ManagementDialog.RenameFolder(folder, listOf(video)), "重命名文件夹")
        compose.runOnIdle {
            assertTrue(library.edit.folderSelecting)
            assertEquals(setOf(folder.id), library.edit.folderSelection)
        }
    }

    @Test fun keyboardDoneStillSubmitsTheVideoRename() {
        val request = ManagementDialog.RenameVideo(video)
        compose.runOnIdle { manager.dialog = request }
        compose.setContent { VideoLibTheme { RenamePill(manager, active = manager.dialog == request) } }
        val field = compose.onNodeWithContentDescription("重命名视频")
        field.performTextReplacement("New.mp4")
        field.performImeAction()
        compose.runOnIdle {
            assertNull(manager.dialog)
            assertEquals(SystemMediaAction.WRITE, manager.systemRequest?.action)
            assertEquals(listOf(video), manager.systemRequest?.videos)
        }
    }

    private fun checkRenameBack(request: ManagementDialog, label: String) {
        val dispatcher = TestBackDispatcher()
        val activity = compose.runOnUiThread {
            object : Activity() {
                override fun getOnBackInvokedDispatcher(): OnBackInvokedDispatcher = dispatcher
            }
        }
        val keyboard = object : SoftwareKeyboardController {
            var visible = false
            override fun show() { visible = true }
            override fun hide() { visible = false }
        }
        compose.runOnIdle { manager.dialog = request }
        compose.setContent {
            VideoLibTheme {
                CompositionLocalProvider(LocalActivity provides activity, LocalSoftwareKeyboardController provides keyboard) {
                    // Keep the outgoing pill mounted, just as AnimatedContent does during exit.
                    RenamePill(manager, active = manager.dialog == request)
                }
            }
        }
        compose.onNodeWithContentDescription(label).performTextReplacement("New name")
        compose.runOnIdle {
            assertTrue(keyboard.visible)
            // Register after the input is focused, so a default-priority handler would lose.
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { keyboard.hide() }
            dispatcher.back()
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertNull("One back must cancel rename, even with the keyboard open", manager.dialog)
            assertFalse(keyboard.visible)
            assertNull(manager.systemRequest)
            assertFalse(manager.busy)
            assertEquals(0, manager.libraryRevision)
            assertEquals("Release the overlay callback during exit", 1, dispatcher.callbacks.size)
        }
    }

    @Test fun folderPickerUsesOneArrowAndPreservesTheDraftAndPath() {
        showDialog(ManagementDialog.CreateFolder)
        val input = compose.onNodeWithContentDescription("文件夹名称")
        input.performTextReplacement("Trips")
        val card = compose.onNodeWithContentDescription("新建文件夹弹窗")
        val before = card.getUnclippedBoundsInRoot()
        openPicker()
        assertEquals(before, card.getUnclippedBoundsInRoot())
        compose.onNodeWithContentDescription("返回表单").performClick()
        compose.waitForIdle()
        input.assertTextEquals("Trips")
        compose.onNodeWithText("Movies/").assertIsDisplayed()
        openPicker()
        compose.onNodeWithText("DCIM/").performClick()
        compose.waitForIdle()
        input.assertTextEquals("Trips")
        compose.onNodeWithText("DCIM/").assertIsDisplayed()
        openPicker()
        compose.runOnIdle {
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()
        input.assertTextEquals("Trips")
        compose.onNodeWithText("DCIM/").assertIsDisplayed()
        compose.onNodeWithText("新建").assertIsEnabled()
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle { assertNull(manager.dialog) }
    }

    @Test fun transfersUseTheSameSingleReturnAction() {
        val request = ManagementDialog.Transfer(listOf(video), emptyList(), copy = true)
        showDialog(request)
        for (copy in listOf(true, false)) {
            compose.runOnIdle { manager.dialog = request.copy(copy = copy) }
            compose.waitForIdle()
            openPicker()
            compose.onNodeWithContentDescription("返回表单").performClick()
            compose.waitForIdle()
            compose.onNodeWithText(if (copy) "复制" else "移动").assertIsEnabled()
            compose.onNodeWithText("取消").performClick()
            compose.runOnIdle { assertNull(manager.dialog) }
        }
    }

    private fun showDialog(request: ManagementDialog) {
        compose.runOnIdle { manager.dialog = request }
        compose.setContent {
            VideoLibTheme { MediaManagementDialogs(manager, rememberHazeState(), listOf(folder)) }
        }
        compose.waitForIdle()
    }

    private fun openPicker() {
        compose.onNodeWithText("保存位置").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("返回表单").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("返回").assertDoesNotExist()
    }

    private class TestBackDispatcher : OnBackInvokedDispatcher {
        val callbacks = linkedMapOf<OnBackInvokedCallback, Int>()
        override fun registerOnBackInvokedCallback(priority: Int, callback: OnBackInvokedCallback) {
            callbacks[callback] = priority
        }
        override fun unregisterOnBackInvokedCallback(callback: OnBackInvokedCallback) {
            callbacks.remove(callback)
        }
        fun back() {
            val top = callbacks.values.max()
            callbacks.entries.last { it.value == top }.key.onBackInvoked()
        }
    }
}
