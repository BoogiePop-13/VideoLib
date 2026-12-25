package com.local.videolib.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.local.videolib.R
import com.local.videolib.data.FolderItem
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.ThumbnailDiskCache
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.data.thumbnailKey
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.theme.VideoLibTheme
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
    private var selection by mutableStateOf(emptySet<String>())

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

    @Test fun oldFolderCaptionHidesWhileTheNewCaptionFadesIn() {
        showPane(inFolders = true)
        val before = frame()
        val start = before.redCoverBounds(minRed = 0.75f)
        compose.runOnIdle {
            scroll.changeView(mode, 1, 48, folders, idOf = FolderItem::id)
            mode = 1
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(64)
        val middle = frame()
        val moving = middle.redCoverBounds(minRed = 0.75f)
        compose.mainClock.advanceTimeBy(900)
        val after = frame()
        val end = after.redCoverBounds(minRed = 0.75f)

        assertTrue("Cover did not move: $start -> $moving -> $end", moving.left > start.left && moving.left < end.left)
        val outgoing = captionInkAtEndpoint(before, middle, start)
        val incoming = captionInkAtEndpoint(after, middle, end)
        assertTrue("Outgoing caption remains at its original position: $outgoing", outgoing < 0.08f)
        assertTrue("Incoming caption did not fade in at its final position: $incoming", incoming in 0.08f..0.94f)
    }

    private fun captionInkAtEndpoint(settled: PixelMap, middle: PixelMap, cover: Rect): Float {
        val x = cover.center.x.toInt()
        val radius = cover.width.toInt() / 6
        val top = (cover.bottom - 39 * compose.density.density).toInt().coerceAtLeast(0)
        val bottom = cover.bottom.toInt().coerceAtMost(settled.height)
        var points = 0
        var ink = 0f
        for (y in top until bottom) for (px in x - radius until x + radius) {
            val reference = settled[px, y]
            if (reference.alpha > 0.9f && minOf(reference.green, reference.blue) > 0.65f) {
                val color = middle[px, y]
                ink += color.alpha * minOf(color.green, color.blue) / minOf(reference.green, reference.blue)
                points++
            }
        }
        assertTrue("Missing settled caption: $cover", points > 20)
        return ink / points
    }

    @Test fun bothFolderGridsPutTheCaptionInsideAPortraitCover() {
        showPane(inFolders = true)
        for (layout in 0..1) {
            compose.runOnIdle { mode = layout }
            compose.mainClock.advanceTimeBy(900)
            compose.waitForIdle()

            val image = compose.onNodeWithContentDescription("Folder 1", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val title = compose.onNodeWithText("Folder 1", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val count = compose.onAllNodesWithText("1", useUnmergedTree = true)
                .fetchSemanticsNodes().map { it.boundsInRoot }
                .single { abs(it.center.x - image.center.x) < 1f }
            val gap = 4 * compose.density.density
            assertEquals(5f / 6f, image.width / image.height, 0.025f)
            assertEquals(image.center.x, title.center.x, 1f)
            assertTrue(title.top > image.center.y && title.bottom < image.bottom)
            assertEquals(gap, count.top - title.bottom, 1f)
            assertEquals(gap, image.bottom - count.bottom, 1f)
        }
    }

    @Test fun folderCoverDimmingStartsAtTheMidpointAndEndsAtTwentyPercent() {
        val photo = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        compose.setContent {
            host = LocalView.current
            FolderCoverImage(photo, null, Modifier.size(120.dp).testTag("folder-photo"))
        }
        val bounds = compose.onNodeWithTag("folder-photo").fetchSemanticsNode().boundsInRoot
        val frame = compose.runOnIdle { host.renderPixels(bounds) }
        fun whiteLevel(position: Float) = frame[frame.width / 2, (frame.height * position).toInt()].red

        assertEquals(1f, whiteLevel(0.25f), 0.02f)
        assertEquals(1f, whiteLevel(0.49f), 0.02f)
        assertEquals(0.90f, whiteLevel(0.75f), 0.02f)
        assertEquals(0.80f, whiteLevel(0.99f), 0.02f)
    }

    @Test fun lightFolderListUsesMonetAndRestoresNeutralTextWhenItIsDisabled() {
        assertFolderListPalette(dark = false)
    }

    @Test @Config(qualifiers = "w412dp-h892dp-port-night-xxhdpi")
    fun darkFolderListUsesMonetAndRestoresNeutralTextWhenItIsDisabled() {
        assertFolderListPalette(dark = true)
    }

    private fun assertFolderListPalette(dark: Boolean) {
        val prefs = PrefsStore(compose.activity)
        val original = prefs.monetColorsEnabled
        try {
            compose.runOnUiThread {
                prefs.monetColorsEnabled = true
                mode = 2
            }
            showPane(inFolders = true)
            compose.mainClock.autoAdvance = true
            val name = compose.onNodeWithText("Folder 1", useUnmergedTree = true)
            val count = compose.onAllNodesWithText("1", useUnmergedTree = true)[1]
            val accent = compose.activity.getColor(
                if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
            )
            val canvas = if (dark) dynamicDarkColorScheme(compose.activity).surface.toArgb()
                else compose.activity.getColor(R.color.library_light_canvas)
            assertEquals(accent, name.textColor())
            val mutedCount = count.textColor()
            assertTrue(mutedCount != accent && ColorUtils.calculateContrast(mutedCount, canvas) >= 4.45)

            compose.runOnIdle { prefs.monetColorsEnabled = false }
            val neutralName = if (dark) 0xFFE5E5E9 else 0xFF1B1B1F
            val neutralCount = if (dark) 0xFFC7C7CC else 0xFF46464C
            assertEquals(neutralName.toInt(), name.textColor())
            assertEquals(neutralCount.toInt(), count.textColor())
        } finally {
            compose.runOnIdle { prefs.monetColorsEnabled = original }
        }
    }

    private fun SemanticsNodeInteraction.textColor(): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.color.toArgb()
    }

    @Test fun aDifferentRevisionOrVolumeCannotBorrowTheCachedFrame() {
        val video = videos.last()
        assertNotNull(repository.cachedThumbnail(video, 720))
        assertNull(repository.cachedThumbnail(video.copy(dateModified = 101L), 720))
        assertNull(repository.cachedThumbnail(video.copy(sizeBytes = 1025), 300))
        assertNull(repository.cachedThumbnail(video.copy(volumeName = "another_volume"), 300))
    }

    @Test fun aSmallerLayoutReusesTheLargerCachedFrame() = runBlocking {
        val video = videos.last()
        val gridFrame = repository.cachedThumbnail(video, 500)
        assertNotNull(gridFrame)
        assertSame(gridFrame, repository.thumbnail(video, 300))
    }

    @Test fun selectingAVideoChangesOnlyTheCircleOnItsCover() {
        showPane(inFolders = false, selecting = true)
        val video = videos.last()
        for (layout in 0..2) {
            compose.runOnIdle { mode = layout }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(900)
            val image = compose.onNodeWithContentDescription(video.name, useUnmergedTree = true)
            val bounds = image.fetchSemanticsNode().boundsInRoot
            fun frame() = compose.runOnIdle { host.renderPixels(bounds) }
            val before = frame()
            compose.onNodeWithContentDescription(video.name).performClick()
            compose.waitForIdle()
            for (elapsed in listOf(96L, 500L)) {
                compose.mainClock.advanceTimeBy(elapsed)
                val after = frame()
                // The circle is confined to the leading 28 dp. The rest of the frame,
                // including the duration badge, must be unchanged during and after the stroke.
                val start = (30 * compose.density.density).toInt()
                val corner = ((if (layout == 2) 6 else 18) * compose.density.density).toInt()
                for (y in 3 until before.height step 7) for (x in start until before.width step 7) {
                    if (x >= before.width - corner && (y < corner || y >= before.height - corner)) continue
                    assertEquals("Cover in view $layout at ($x,$y)", before[x, y], after[x, y])
                }
            }
            assertEquals(setOf(video.uriString), selection)
            val center = ((if (layout == 2) 15 else 17) * compose.density.density).toInt()
            assertTrue(before[center, center] != frame()[center, center])
            compose.onNodeWithContentDescription(video.name).performClick()
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(600)
            assertTrue(selection.isEmpty())
        }
    }

    private fun showPane(inFolders: Boolean, selecting: Boolean = false) {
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
                    VideosPane(videos, repository, selection, selecting, mode, emptyMap(), scroll,
                        active = true, header = header, manageAccess = null, modifier = pane,
                        onOpen = { video ->
                            selection = if (video.uriString in selection) emptySet() else setOf(video.uriString)
                        }, onLongPress = {})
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
                if (inFolders) scroll.changeView(mode, layout, 48, folders, idOf = FolderItem::id)
                else scroll.changeView(mode, layout, 48, videos, idOf = VideoItem::uriString)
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
        assertEquals(if (inFolders) 68f else 88f, cover().width / compose.density.density, 1f)
    }

    private fun cover(): Rect = frame().redCoverBounds(minRed = 0.75f)

    private fun frame(): PixelMap {
        val bounds = compose.onNodeWithTag("media-pane").fetchSemanticsNode().boundsInRoot
        return compose.runOnIdle { host.renderPixels(bounds) }
    }
}
