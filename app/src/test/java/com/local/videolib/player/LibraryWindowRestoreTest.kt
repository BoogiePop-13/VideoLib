package com.local.videolib.player

import android.Manifest
import android.os.Looper
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.compose.ui.platform.ComposeView
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowContentResolver
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.view.children
import androidx.core.view.descendants
import androidx.compose.ui.test.performScrollToIndex
import androidx.lifecycle.ViewModelProvider
import com.local.videolib.data.PrefsStore
import com.local.videolib.ui.LibraryViewModel
import com.local.videolib.ui.VideoLibraryScreen
import com.local.videolib.ui.components.OneUiCollapsingPageView
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.components.PillMenuOverlayHost
import com.local.videolib.ui.theme.VideoLibTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port", shadows = [FixtureMediaStore::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryWindowRestoreTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()

    @Test fun gridIsAbsentThroughoutPlaybackAndReturnsAtItsOldRow() = roundTrip(folder = false, mode = 0)

    @Test fun insideFolderListKeepsItsFolderAndScrollOffset() = roundTrip(folder = true, mode = 2)

    private fun pages() = (compose.activity.window.decorView as ViewGroup)
        .descendants.filterIsInstance<OneUiCollapsingPageView>().toList()

    private fun header(): OneUiCollapsingPageView = pages().single()

    private fun OneUiCollapsingPageView.windowX(): Int =
        IntArray(2).also { getLocationInWindow(it) }[0]

    private fun setExpanded(value: Boolean) {
        compose.runOnIdle { header().root.setExpanded(value, false) }
        compose.mainClock.advanceTimeBy(96)
        compose.waitForIdle()
    }

    @Test fun folderEntryAndBackSlideTheFullPageAtBothHeaderSizes() {
        showLibrary(folder = true, mode = 0)
        compose.mainClock.autoAdvance = false
        val name = compose.runOnIdle { model.filteredFolders.first().name }
        for (expanded in listOf(false, true)) {
            setExpanded(expanded)
            val homeHeight = compose.runOnIdle { header().headerHeightPx.intValue }
            compose.onNodeWithText(name).performClick()
            verifyFolderPageFrames("文件夹", name)
            compose.onNodeWithTag("library-tab-1").assertDoesNotExist()
            compose.runOnIdle { assertEquals(1f, header().glass.coverExpansion, 0f) }
            if (!expanded) setExpanded(false)
            compose.runOnIdle {
                if (expanded) compose.activity.onBackPressedDispatcher.onBackPressed()
                else header().root.toolbar.children.filterIsInstance<ImageButton>().first().performClick()
            }
            verifyFolderPageFrames(name, "文件夹")
            compose.onNodeWithTag("library-tab-1").assertIsDisplayed().assertIsEnabled()
            compose.runOnIdle { assertEquals(homeHeight, header().headerHeightPx.intValue) }
        }
    }

    private fun verifyFolderPageFrames(before: String, after: String) {
        val entering = before == "文件夹"
        val offsets = mutableListOf<Int>()
        repeat(23) {
            compose.mainClock.advanceTimeByFrame()
            compose.runOnUiThread {
                shadowOf(Looper.getMainLooper()).idle()
                val visible = pages()
                for (page in visible) {
                    val root = page.root
                    val title = root.collapsedTitle.toString()
                    val parent = title == "文件夹"
                    assertTrue(title == before || title == after)
                    assertEquals(if (parent) "1 个文件夹" else "96 个视频", root.collapsedSubtitle.toString())
                    assertEquals(!parent, root.toolbar.navigationIcon != null)
                    val actions = root.toolbar.children.filterIsInstance<ComposeView>().single()
                    assertEquals(0f, actions.translationY, 0f)
                    assertEquals(1f, actions.transitionAlpha, 0f)
                    root.appBarLayout.descendants.filterIsInstance<TextView>()
                        .filter { it.text.toString() == title || it.text.toString() == root.collapsedSubtitle.toString() }
                        .forEach { assertEquals(1f, it.transitionAlpha, 0f) }
                }
                if (visible.size == 2) {
                    val home = visible.single { it.root.collapsedTitle.toString() == "文件夹" }
                    val child = visible.single { it !== home }
                    val x = home.windowX()
                    if (x in (-home.width + 1) until 0) {
                        assertEquals("The page edges must meet", x + home.width, child.windowX())
                        offsets += x
                    }
                }
            }
        }
        compose.waitForIdle()
        assertTrue("Missing full-page motion: $offsets", offsets.distinct().size >= 3)
        assertTrue("Unexpected direction: $offsets", offsets.zipWithNext().all { (a, b) ->
            if (entering) b <= a else b >= a
        })
        compose.runOnIdle {
            assertEquals(after, header().root.collapsedTitle.toString())
            assertEquals(0, header().windowX())
        }
    }

    @Test @Config(qualifiers = "w412dp-h892dp-port-night")
    fun expandedFolderListKeepsItsRowHeightAndSlidesTheBottomTabsWithIt() {
        showLibrary(folder = true, mode = 2)
        compose.mainClock.autoAdvance = false
        setExpanded(true)
        val row = compose.onNodeWithText(compose.runOnIdle { model.filteredFolders.first().name })
        val rowNode = row.fetchSemanticsNode()
        val top = rowNode.positionInRoot.y
        val tabs = compose.onNodeWithTag("library-tab-1").fetchSemanticsNode()
        val tabStart = tabs.positionInWindow.x
        row.performClick()
        repeat(13) { i ->
            compose.mainClock.advanceTimeByFrame()
            compose.runOnUiThread {
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals("Outgoing row shifted on frame $i", top, rowNode.positionInRoot.y, 1f)
                val home = pages().single { it.root.collapsedTitle.toString() == "文件夹" }
                assertEquals("Tabs should travel with the header", home.windowX().toFloat(),
                    tabs.positionInWindow.x - tabStart, 1f)
            }
        }
        compose.mainClock.advanceTimeBy(240)
        compose.onNodeWithTag("library-tab-1").assertDoesNotExist()
    }

    @Test fun reversingFolderEntryRestoresTheOriginalControlsAndTitle() {
        showLibrary(folder = true, mode = 1)
        compose.mainClock.autoAdvance = false
        setExpanded(true)
        val top = compose.runOnIdle { header().headerHeightPx.intValue }
        val name = compose.runOnIdle { model.filteredFolders.first().name }
        for (elapsed in listOf(64L, 176L)) {
            compose.onNodeWithText(name).performClick()
            compose.mainClock.advanceTimeBy(elapsed)
            val parent = compose.runOnUiThread {
                shadowOf(Looper.getMainLooper()).idle()
                pages().single { it.root.collapsedTitle.toString() == "文件夹" }
            }
            val previousX = compose.runOnUiThread { parent.windowX() }
            assertTrue(previousX in (-parent.width + 1) until 0)
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.mainClock.advanceTimeByFrame()
            compose.runOnUiThread {
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(kotlin.math.abs(previousX - parent.windowX()) < parent.width / 4)
            }
            compose.mainClock.advanceTimeBy(400)
            compose.runOnIdle {
                assertEquals(null, model.currentFolder)
                assertEquals("文件夹", header().root.collapsedTitle.toString())
                assertEquals(0, header().windowX())
                assertEquals(top, header().headerHeightPx.intValue)
            }
            compose.onNodeWithTag("library-tab-1").assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithContentDescription("搜索").assertIsDisplayed().assertIsEnabled()
        }
    }

    @Test fun folderBackRestoresTheExpandedOrCollapsedParentIndependently() {
        showLibrary(folder = true, mode = 0)
        val compact = compose.runOnIdle { header().headerHeightPx.intValue }
        setExpanded(true)
        val expanded = compose.runOnIdle { header().headerHeightPx.intValue }
        assertTrue("Expand the folder header first", expanded > compact)
        val folder = compose.runOnIdle { model.filteredFolders.first() }
        repeat(2) { turn ->
            val expectExpanded = turn == 0
            if (!expectExpanded) setExpanded(false)
            compose.onNodeWithText(folder.name).performClick()
            compose.mainClock.advanceTimeBy(350)
            compose.runOnIdle {
                assertEquals(folder.id, model.currentFolder?.id)
                assertEquals("Start each detail page expanded", 1f, header().glass.coverExpansion, 0f)
            }
            if (expectExpanded) setExpanded(false)
            compose.runOnIdle {
                if (expectExpanded) compose.activity.onBackPressedDispatcher.onBackPressed()
                else header().root.toolbar.children.filterIsInstance<ImageButton>().first().performClick()
            }
            compose.mainClock.advanceTimeBy(350)
            compose.runOnIdle {
                assertNull(model.currentFolder)
                assertEquals(if (expectExpanded) expanded else compact, header().headerHeightPx.intValue)
            }
        }
    }

    @Test fun expandedParentAndFoldedFolderSurvivePlayback() {
        showLibrary(folder = true, mode = 1)
        setExpanded(true)
        val before = compose.runOnIdle { header().headerHeightPx.intValue }
        compose.onNodeWithText("Travel").performClick()
        compose.waitForIdle()
        setExpanded(false)
        compose.runOnIdle { playing = true }
        compose.onNodeWithTag("player-window").assertIsDisplayed()
        compose.runOnIdle { playing = false }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals("Travel", model.currentFolder?.name)
            val detail = header()
            assertEquals(-detail.root.appBarLayout.totalScrollRange, detail.root.appBarLayout.top)
            assertEquals(0f, detail.glass.coverExpansion, 0f)
            header().root.toolbar.children.filterIsInstance<ImageButton>().first().performClick()
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertNull(model.currentFolder)
            assertEquals(before, header().headerHeightPx.intValue)
        }
    }

    private var playing by mutableStateOf(false)
    private lateinit var model: LibraryViewModel

    private fun showLibrary(folder: Boolean, mode: Int) {
        compose.runOnUiThread {
            val activity = compose.activity
            shadowOf(activity.application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
            PrefsStore(activity).apply { lastLibraryTab = if (folder) 1 else 0; viewMode = mode }
            ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, FixtureVideos())
            model = ViewModelProvider(activity)[LibraryViewModel::class.java]
        }
        compose.setContent {
            VideoLibTheme {
                PlaybackPages(
                    playing = playing,
                    library = {
                        PillMenuOverlayHost { VideoLibraryScreen() }
                    },
                    player = { Box(Modifier.fillMaxSize().testTag("player-window")) },
                )
            }
        }
        compose.waitUntil(10_000) { !model.loading }
        compose.waitForIdle()
    }

    private fun roundTrip(folder: Boolean, mode: Int) {
        showLibrary(folder, mode)
        compose.runOnIdle {
            assertEquals(96, model.videos.size)
            if (folder) model.openFolder(model.folders.single())
        }
        compose.waitForIdle()
        fun visiblePane(): SemanticsNodeInteraction {
            val media = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            val index = media.fetchSemanticsNodes().indexOfFirst { !it.boundsInRoot.isEmpty }
            check(index >= 0) { "No media pane" }
            return media[index]
        }
        fun scrollPosition() = visiblePane().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        visiblePane().performScrollToIndex(43)
        compose.waitForIdle()
        val before = scrollPosition()
        assertTrue("Test must start below the top", before > 0f)
        repeat(2) {
            compose.runOnIdle { playing = true }
            compose.waitForIdle()
            compose.onNodeWithTag("player-window").assertIsDisplayed()
            compose.onNodeWithContentDescription("搜索").assertDoesNotExist()
            compose.runOnIdle { playing = false }
            compose.waitForIdle()
            compose.onNodeWithTag("player-window").assertDoesNotExist()
            compose.onNodeWithContentDescription("搜索").assertIsDisplayed()
            assertEquals(before, scrollPosition(), 0.01f)
            if (folder) assertEquals("Travel", model.currentFolder?.name)
        }
    }
}

@Implements(MediaStore::class)
class FixtureMediaStore {
    companion object {
        @Implementation
        @JvmStatic fun getExternalVolumeNames(context: Context) = setOf(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        @Implementation
        @JvmStatic fun getVersion(context: Context, volume: String): String =
            throw UnsupportedOperationException("No incremental reads in this fixture")
    }
}

private class FixtureVideos : ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: Uri) = "video/mp4"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = error("Unexpected insert")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = error("Unexpected delete")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = error("Unexpected update")
    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?,
    ): MatrixCursor {
        val columns = requireNotNull(projection)
        val cursor = MatrixCursor(columns)
        for (id in 1L..96) {
            cursor.addRow(columns.map { key ->
                when (key) {
                    MediaStore.Video.Media._ID -> id
                    MediaStore.MediaColumns.DISPLAY_NAME -> "Clip $id.mp4"
                    MediaStore.MediaColumns.SIZE -> 4096L
                    MediaStore.MediaColumns.DURATION -> 60_000L
                    MediaStore.MediaColumns.BUCKET_ID -> 12L
                    MediaStore.MediaColumns.BUCKET_DISPLAY_NAME -> "Travel"
                    MediaStore.MediaColumns.RELATIVE_PATH -> "Movies/Travel/"
                    MediaStore.MediaColumns.VOLUME_NAME -> MediaStore.VOLUME_EXTERNAL_PRIMARY
                    MediaStore.MediaColumns.MIME_TYPE -> "video/mp4"
                    MediaStore.MediaColumns.DATE_MODIFIED -> 1000L * id
                    else -> null
                }
            })
        }
        return cursor
    }
}
