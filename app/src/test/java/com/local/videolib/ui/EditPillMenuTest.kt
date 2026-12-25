package com.local.videolib.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.local.videolib.R
import com.local.videolib.data.FolderItem
import com.local.videolib.data.VideoItem
import com.local.videolib.ui.components.EditPillAction
import com.local.videolib.ui.components.EditPillContent
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.components.PillMenuOverlayHost
import com.local.videolib.ui.theme.VideoLibTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditPillMenuTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var manager: MediaManagementViewModel
    private val first = VideoItem(1L, "content://media/external_primary/video/media/1", "One.mp4", 1000, 24, 2L, "Camera", 1L)
    private val second = first.copy(id = 2L, uriString = "content://media/external_primary/video/media/2")

    private fun open(request: ManagementDialog, compact: Boolean = false) {
        compose.runOnUiThread { manager = ViewModelProvider(compose.activity)[MediaManagementViewModel::class.java] }
        compose.setContent {
            VideoLibTheme {
                val haze = rememberHazeState()
                val host = if (compact) Modifier.height(250.dp) else Modifier.fillMaxSize()
                PillMenuOverlayHost(host.padding(bottom = 24.dp)) {
                    Box(Modifier.fillMaxSize().hazeSource(haze))
                    EditPillContent(
                        actions = listOf(
                            EditPillAction("删除", R.drawable.ic_lucide_trash) {},
                            EditPillAction("更多", R.drawable.ic_lucide_more) { manager.dialog = request },
                        ),
                        modifier = Modifier.align(Alignment.BottomCenter).testTag("editor"),
                    ) { top -> MediaManagementMenu(manager, haze, top) }
                }
            }
        }
        val pill = compose.onNodeWithTag("editor")
        val before = pill.getUnclippedBoundsInRoot()
        compose.onNodeWithText("更多").performClick()
        compose.waitForIdle()
        compose.onNode(isPopup()).assertExists()
        compose.onNodeWithText("移动到").assertIsDisplayed()
        compose.onNodeWithText("复制到").assertIsDisplayed()
        compose.onNodeWithText("更多").assertIsDisplayed()
        compose.onNodeWithText("删除").assertIsDisplayed()
        assertEquals(before, pill.getUnclippedBoundsInRoot())
    }

    @Test fun limitedSpaceScrollsTheMenuInsteadOfCoveringTheEditor() {
        open(ManagementDialog.VideoMenu(listOf(first)), compact = true)
        val room = compose.onNodeWithTag("editor").getUnclippedBoundsInRoot().top - 12.dp
        val viewport = compose.onNode(hasScrollAction() and hasAnyAncestor(isPopup()), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val cardHeight = viewport.bottom - viewport.top + 16.dp
        assertTrue("Menu card height $cardHeight, space above editor $room", cardHeight <= room)
        compose.onNodeWithText("视频详情").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(ManagementDialog.VideoDetails(first), manager.dialog) }
    }

    @Test fun singleVideoCanOpenDetailsFromASeparatePopup() {
        open(ManagementDialog.VideoMenu(listOf(first)))
        compose.onNodeWithText("重命名").assertIsDisplayed()
        compose.onNodeWithText("视频详情").performClick()
        compose.waitForIdle()
        compose.onNode(isPopup()).assertDoesNotExist()
        compose.runOnIdle { assertEquals(ManagementDialog.VideoDetails(first), manager.dialog) }
    }

    @Test fun renameIsNotClearedWhenThePopupFinishesClosing() {
        open(ManagementDialog.VideoMenu(listOf(first)))
        compose.onNodeWithText("重命名").performClick()
        compose.waitForIdle()
        compose.onNode(isPopup()).assertDoesNotExist()
        compose.runOnIdle { assertEquals(ManagementDialog.RenameVideo(first), manager.dialog) }
    }

    @Test fun multipleVideosKeepBothItemsWhenHandingOffToMove() {
        val videos = listOf(first, second)
        open(ManagementDialog.VideoMenu(videos))
        compose.onNodeWithText("重命名").assertDoesNotExist()
        compose.onNodeWithText("视频详情").assertDoesNotExist()
        compose.onNodeWithText("移动到").performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(ManagementDialog.Transfer(videos, emptyList(), false), manager.dialog) }
    }

    @Test @Config(qualifiers = "w892dp-h412dp-land-night")
    fun folderCopyKeepsItsFolderAndDoesNotShowVideoActions() {
        val folders = listOf(FolderItem(2L, "Camera", 1, first))
        open(ManagementDialog.FolderMenu(folders, listOf(first)))
        compose.onNodeWithText("重命名").assertDoesNotExist()
        compose.onNodeWithText("视频详情").assertDoesNotExist()
        compose.onNodeWithText("复制到").performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(ManagementDialog.Transfer(listOf(first), folders, true), manager.dialog) }
    }
}
