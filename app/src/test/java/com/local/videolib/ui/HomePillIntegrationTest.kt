package com.local.videolib.ui

import android.Manifest
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.local.videolib.data.LibraryProjectionBuilder
import com.local.videolib.data.LibraryProjectionInput
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.VideoItem
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.components.PillMenuOverlayHost
import com.local.videolib.ui.theme.VideoLibTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomePillIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var library: LibraryViewModel
    private val videos = (1L..80L).map { index ->
        VideoItem(index, "content://media/external_primary/video/media/$index", "Clip $index.mp4",
            60_000, 4096, index, "Camera $index", index * 1000, "Movies/Camera $index/")
    }

    private fun showLibrary(tab: Int, mode: Int) {
        compose.runOnUiThread {
            val activity = compose.activity
            shadowOf(activity.application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
            PrefsStore(activity).apply { lastLibraryTab = tab; viewMode = mode }
            library = ViewModelProvider(activity)[LibraryViewModel::class.java]
        }
        compose.setContent {
            VideoLibTheme { PillMenuOverlayHost { VideoLibraryScreen() } }
        }
        compose.waitUntil(8_000) { !library.loading }
        compose.waitForIdle()
        compose.runOnIdle {
            library.applyProjection(LibraryProjectionBuilder().build(LibraryProjectionInput(videos)))
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    @Test fun videoGridHidesAndRestoresBothNativeToolbarAndFloatingTabs() {
        showLibrary(tab = 0, mode = 0)
        verifyHomeFade()
    }

    @Test @Config(qualifiers = "w412dp-h892dp-port-night")
    fun folderListHidesAndRestoresBothNativeToolbarAndFloatingTabs() {
        showLibrary(tab = 1, mode = 2)
        verifyHomeFade()
    }

    private fun verifyHomeFade() {
        val search = compose.onNodeWithContentDescription("搜索")
        val tabs = compose.onNodeWithTag("library-tab-1")
        search.assertIsDisplayed()
        tabs.assertIsDisplayed()
        val top = search.getUnclippedBoundsInRoot()
        val bottom = tabs.getUnclippedBoundsInRoot()
        val media = startDrag()
        assertEquals(top, search.assertIsDisplayed().getUnclippedBoundsInRoot())
        assertEquals(bottom, tabs.assertIsDisplayed().getUnclippedBoundsInRoot())
        fling(media)
        search.assertIsNotDisplayed()
        tabs.assertIsNotDisplayed()
        // Touch again without crossing touch slop. Controls should return while held.
        media.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(400)
        assertEquals(top, search.assertIsDisplayed().assertIsEnabled().getUnclippedBoundsInRoot())
        assertEquals(bottom, tabs.assertIsDisplayed().assertIsEnabled().getUnclippedBoundsInRoot())
        media.performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
        search.performClick()
        compose.waitForIdle()
        val close = compose.onNodeWithContentDescription("关闭搜索")
        close.assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        fling(startDrag())
        close.assertIsDisplayed().assertIsEnabled()
    }

    @Test fun twoColumnEditModeKeepsTheCancelActionAvailable() {
        showLibrary(tab = 0, mode = 1)
        compose.runOnIdle { library.toggle(videos.first()) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        fling(startDrag())
        compose.onNodeWithContentDescription("取消").assertIsDisplayed().assertIsEnabled()
    }

    private fun fling(page: SemanticsNodeInteraction) {
        page.performTouchInput {
            repeat(6) { moveBy(Offset(0f, -48.dp.toPx()), delayMillis = 16) }
            up()
        }
        compose.mainClock.advanceTimeBy(448)
        compose.waitForIdle()
    }

    private fun startDrag(): SemanticsNodeInteraction {
        val media = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        val visible = media.fetchSemanticsNodes().indexOfFirst { !it.boundsInRoot.isEmpty }
        check(visible >= 0) { "No visible library pane" }
        val page = media[visible]
        page.performTouchInput { down(Offset(center.x, height * 0.9f)) }
        repeat(24) {
            page.performTouchInput { moveBy(Offset(0f, -12.dp.toPx()), delayMillis = 16) }
            compose.mainClock.advanceTimeByFrame()
        }
        compose.waitForIdle()
        return page
    }
}
