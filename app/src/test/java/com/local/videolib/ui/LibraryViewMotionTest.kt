package com.local.videolib.ui

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryViewMotionTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var host: View
    private lateinit var position: LibraryScrollPosition
    private var mode by mutableIntStateOf(0)
    private var active by mutableStateOf(true)
    private val keys = (1L..60L).toList()

    @Before fun showMedia() {
        compose.setContent {
            host = LocalView.current
            position = rememberLibraryScrollPosition()
            LibraryViewTransition(mode, active, 6.dp, Modifier.size(360.dp, 280.dp).testTag("pane")) { layout ->
                if (layout == 2) {
                    LazyColumn(Modifier.fillMaxSize(), state = position.list) {
                        item { Spacer(Modifier.height(12.dp)) }
                        items(keys, key = { it }) { id ->
                            Box(Modifier.fillMaxWidth().height(66.dp)) {
                                Spacer(Modifier.width(88.dp).height(50.dp).libraryCover(id, 6.dp)
                                    .background(if (id == 2L) Color.Red else Color.Blue))
                                Spacer(Modifier.align(Alignment.TopEnd).size(64.dp, 32.dp)
                                    .libraryCaption().background(Color.Green))
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        GridCells.Fixed(if (layout == 0) 3 else 2),
                        Modifier.fillMaxSize(),
                        state = position.gridFor(layout),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(Modifier.height(12.dp))
                        }
                        items(keys, key = { it }) { id ->
                            Spacer(Modifier.fillMaxWidth().height(if (layout == 0) 120.dp else 101.dp)
                                .libraryCover(id, 18.dp)
                                .background(if (id == 2L) Color.Red else Color.Blue))
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    @Test fun eachSwitchMovesAndResizesTheSameCoverBeforeReachingItsDestination() {
        val three = cover()
        for (target in listOf(1, 2, 0)) {
            val start = cover()
            change(target)
            val middle = cover()
            compose.mainClock.advanceTimeBy(900)
            val end = cover()
            assertBetween(middle.left, start.left, end.left)
            assertBetween(middle.width, start.width, end.width)
            if (target != 1) assertBetween(middle.top, start.top, end.top)
        }
        assertEquals(three, cover())
    }

    @Test fun fastRepeatsContinueFromTheInFlightBoundsAndSettleOnTheLastMode() {
        val start = cover()
        change(1)
        val half = cover()
        assertTrue(half.left > start.left)
        change(2, 32)
        val next = cover()
        assertTrue("jump ${half.left} -> ${next.left}", abs(half.left - next.left) < 32f)
        change(0, 48)
        compose.mainClock.advanceTimeBy(900)
        assertEquals(start, cover())
    }

    @Test fun hiddenPaneAdoptsItsNewLayoutWithoutAnOffscreenAnimation() {
        compose.runOnIdle { active = false }
        change(2)
        val snapped = cover()
        assertEquals(88f, snapped.width, 1f)
        compose.mainClock.advanceTimeBy(900)
        assertEquals(snapped, cover())
    }

    @Test fun captionsAppearAfterTheCoversHaveMovedAside() {
        change(1, 900)
        change(2)
        val crossing = frame()[328, 28]
        assertTrue("Caption visible under moving covers: $crossing", crossing.green * crossing.alpha < 0.1f)
        compose.mainClock.advanceTimeBy(64)
        val revealed = frame()[328, 28]
        assertTrue("Caption still faint after 176 ms: $revealed", revealed.green * revealed.alpha > 0.75f)
        compose.mainClock.advanceTimeBy(636)
        assertEquals(Color.Green, frame()[328, 28])
        change(0)
        val leaving = frame()[328, 28]
        assertTrue("Old caption still visible: $leaving", leaving.green * leaving.alpha < 0.1f)
    }

    @Test fun switchingAgainWhileScrolledKeepsTheVisibleItemUnderTheHeader() {
        compose.runOnIdle { position.gridFor(0).requestScrollToItem(23, -12) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(48)
        val anchor = compose.runOnIdle {
            position.gridFor(0).layoutInfo.visibleItemsInfo
                .first { it.index > 0 && it.offset.y + it.size.height > 12 }.key
        }
        assertTrue((anchor as Long) > 10L)
        change(1, 80)
        change(2, 48)
        compose.mainClock.advanceTimeBy(900)
        compose.runOnIdle {
            val visible = position.list.layoutInfo.visibleItemsInfo
                .first { it.index > 0 && it.offset + it.size > 12 }
            assertEquals(anchor, visible.key)
        }
    }

    private fun assertBetween(value: Float, from: Float, to: Float) {
        assertTrue("$value should be between $from and $to", value > minOf(from, to) && value < maxOf(from, to))
    }

    private fun change(target: Int, elapsed: Long = 112) {
        compose.runOnIdle {
            position.changeView(mode, target, 12, keys) { it }
            mode = target
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(elapsed)
    }

    // Check the actual drawing, including the shared-element overlay, rather than just its target cell.
    private fun cover(): Rect = frame().redCoverBounds()

    private fun frame(): PixelMap {
        val bounds = compose.onNodeWithTag("pane").fetchSemanticsNode().boundsInRoot
        return compose.runOnIdle { host.renderPixels(bounds) }
    }
}
