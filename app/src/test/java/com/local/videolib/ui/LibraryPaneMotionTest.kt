package com.local.videolib.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.local.videolib.data.FolderItem
import com.local.videolib.data.ThumbnailDiskCache
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.data.thumbnailKey
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.theme.VideoLibTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryPaneMotionTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var host: View
    private lateinit var repository: VideoRepository
    private lateinit var scroll: LibraryScrollPosition
    private val videos = listOf("external_primary", "volume_b").map { volume ->
        VideoItem(9L, "content://media/$volume/video/media/9", "$volume.mp4",
            60_000, 1024, 2, "Folder", 100L, volumeName = volume)
    }
    private val folders = videos.mapIndexed { index, video ->
        FolderItem(index.toLong(), "Folder $index", 1, video)
    }
    private var mode by mutableIntStateOf(0)

    @Before fun loadOnlyTheThreeColumnThumbnails() {
        val activity = compose.activity
        // Robolectric replaces the application cache directory between tests. Isolate the
        // repository as well so another test's process singleton cannot supply a stale index.
        repository = VideoRepository::class.java.getDeclaredConstructor(Context::class.java)
            .apply { isAccessible = true }.newInstance(activity.applicationContext)
        val cache = ThumbnailDiskCache(File(activity.applicationContext.cacheDir, "thumbs"))
        videos.forEachIndexed { index, video ->
            val image = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
            image.eraseColor(if (index == 1) Color.RED else Color.BLUE)
            check(cache.put(thumbnailKey(video, 500)) { file ->
                file.outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
            })
        }
        runBlocking {
            videos.forEach { assertNotNull(it.name, repository.thumbnail(it, 500)) }
        }
    }

    @Test fun videoKeepsItsFrameWhenTheTargetSizeIsMissing() {
        showPane(inFolders = false)
        checkCoverMotion(inFolders = false)
        compose.onNodeWithText("volume_b.mp4").assertIsDisplayed()
    }

    @Test fun folderCoverCanMoveBeyondItsOldRoundedCard() {
        showPane(inFolders = true)
        checkCoverMotion(inFolders = true)
        compose.onNodeWithText("Folder 1").assertIsDisplayed()
    }

    @Test fun aDifferentRevisionOrVolumeCannotBorrowTheCachedFrame() {
        val video = videos.last()
        assertNotNull(repository.cachedThumbnail(video, 720))
        assertNull(repository.cachedThumbnail(video.copy(dateModified = 101L), 720))
        assertNull(repository.cachedThumbnail(video.copy(sizeBytes = 1025), 300))
        assertNull(repository.cachedThumbnail(video.copy(volumeName = "another_volume"), 300))
    }

    private fun showPane(inFolders: Boolean) {
        compose.setContent {
            host = LocalView.current
            scroll = rememberLibraryScrollPosition()
            val header: @Composable () -> Unit = { Spacer(Modifier.height(16.dp)) }
            val pane = Modifier.size(360.dp, 276.dp).testTag("media-pane")
            VideoLibTheme {
                if (inFolders) {
                    FoldersPane(folders, repository, emptySet(), false, emptySet(), mode, scroll,
                        active = true, header = header, modifier = pane, onOpen = {}, onLongPress = {})
                } else {
                    VideosPane(videos, repository, emptySet(), false, mode, emptyMap(), scroll,
                        active = true, header = header, manageAccess = null, modifier = pane,
                        onOpen = {}, onLongPress = {})
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun checkCoverMotion(inFolders: Boolean) {
        val initial = cover()
        for (layout in 1..2) {
            val before = cover()
            compose.runOnIdle {
                if (inFolders) scroll.changeView(mode, layout, 48, folders, FolderItem::id)
                else scroll.changeView(mode, layout, 48, videos, VideoItem::uriString)
                mode = layout
            }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(112)
            val mid = cover()
            compose.mainClock.advanceTimeBy(900)
            val end = cover()
            assertTrue("$before -> $mid -> $end",
                mid.left > minOf(before.left, end.left) && mid.left < maxOf(before.left, end.left))
            assertTrue("$before -> $mid -> $end",
                mid.width > minOf(before.width, end.width) && mid.width < maxOf(before.width, end.width))
        }
        assertTrue(cover().top > initial.top)
        assertEquals(if (inFolders) 56f else 88f, cover().width / compose.density.density, 1f)
    }

    private fun cover(): Rect {
        val bounds = compose.onNodeWithTag("media-pane").fetchSemanticsNode().boundsInRoot
        return compose.runOnIdle { host.renderPixels(bounds) }.redCoverBounds()
    }
}
