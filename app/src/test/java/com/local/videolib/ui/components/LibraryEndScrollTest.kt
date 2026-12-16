package com.local.videolib.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.local.videolib.data.LibraryProjectionBuilder
import com.local.videolib.data.LibraryProjectionInput
import com.local.videolib.data.VideoItem
import com.local.videolib.ui.LibraryViewModel
import com.local.videolib.ui.theme.VideoLibTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryEndScrollTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()

    @Test fun oneThumbDragReachesTheLastVideoInListView() = assertEndReached(columns = 1)

    @Test fun oneThumbDragReachesTheLastVideoInTwoColumns() = assertEndReached(columns = 2)

    @Test fun oneThumbDragReachesTheIncompleteLastRowInThreeColumns() = assertEndReached(columns = 3)

    private fun assertEndReached(columns: Int) {
        val videos = (1L..1_000L).map { id ->
            VideoItem(id, "content://media/external_primary/video/media/$id", "VID_$id.mp4",
                120_000, 2_048, 1L, "Camera", id * 1000, "DCIM/Camera/")
        }
        val projection = LibraryProjectionBuilder().build(LibraryProjectionInput(videos))
        val library = compose.runOnUiThread {
            ViewModelProvider(compose.activity)[LibraryViewModel::class.java].apply {
                applyProjection(projection)
            }
        }
        val headerHeight = 64.dp
        val list = LazyListState()
        val grid = LazyGridState()
        val scroll = if (columns == 1) list else grid
        compose.setContent {
            VideoLibTheme {
                val heightPx = with(LocalDensity.current) { headerHeight.roundToPx() }
                val header = remember(heightPx) { mutableIntStateOf(heightPx) }
                val displayed = library.visibleVideos
                Box(Modifier.size(320.dp, 560.dp).testTag("library-viewport")) {
                    if (columns == 1) {
                        LazyColumn(Modifier.fillMaxSize(), state = list) {
                            item { Box(Modifier.fillMaxWidth().height(headerHeight)) }
                            items(displayed, key = { it.uriString }) { Box(Modifier.fillMaxWidth().height(56.dp)) }
                        }
                    } else {
                        LazyVerticalGrid(GridCells.Fixed(columns), Modifier.fillMaxSize(), state = grid) {
                            item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.fillMaxWidth().height(headerHeight)) }
                            items(displayed, key = { it.uriString }) { Box(Modifier.fillMaxWidth().height(96.dp)) }
                        }
                    }
                    OneUiPageScrollbar(scroll, header)
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("library-viewport").performTouchInput {
            swipe(center, center - Offset(0f, 56.dp.toPx()), durationMillis = 500)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(208)
        compose.onNodeWithTag("library-viewport").performTouchInput {
            val x = width - 12.dp.toPx()
            swipe(Offset(x, (headerHeight + 4.dp).toPx()), Offset(x, height - 2.dp.toPx()), durationMillis = 180)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            // The full-width title spacer occupies index zero in all three layouts.
            val lastIndex = if (columns == 1) list.layoutInfo.visibleItemsInfo.last().index
                else grid.layoutInfo.visibleItemsInfo.last().index
            assertEquals(videos.size, lastIndex)
            assertFalse(scroll.canScrollForward)
        }
    }
}
