package com.local.videolib.ui.components

import android.view.View
import android.view.ViewConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.renderPixels
import com.local.videolib.ui.theme.VideoLibTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
class OneUiPageScrollbarComposeTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private val header = mutableIntStateOf(0)
    private lateinit var host: View

    @Test fun idleAndRestoredListsHideTheThumbAndAllowTapsOnTheEdge() {
        val state = LazyListState()
        var clicks = 0
        render(state, onClick = { clicks++ }) {
            LazyColumn(Modifier.fillMaxSize(), state = state) {
                items(100) { Box(Modifier.fillMaxWidth().height(56.dp)) }
            }
        }
        assertFalse(thumbVisible())
        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            click(Offset(width - 12.dp.toPx(), 22.dp.toPx()))
        }
        compose.runOnIdle {
            assertEquals(1, clicks)
            state.requestScrollToItem(20)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(300)
        assertFalse(thumbVisible())
    }

    @Test fun switchingPanesDoesNotTransferTheVisibleThumbOrItsFade() {
        val first = LazyListState()
        val second = LazyListState(10)
        var current by mutableStateOf(first)
        compose.setContent {
            host = LocalView.current
            VideoLibTheme {
                Box(Modifier.size(320.dp, 560.dp).background(Color.White).testTag("scrollbar-viewport")) {
                    LazyColumn(Modifier.fillMaxSize(), state = current) {
                        items(100) { Box(Modifier.fillMaxWidth().height(56.dp)) }
                    }
                    OneUiPageScrollbar(current, header)
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        revealThumb()
        compose.runOnIdle { current = second }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(32)
        assertFalse(thumbVisible())
        revealThumb()
        compose.mainClock.advanceTimeBy(
            ViewConfiguration.getScrollDefaultDelay().toLong() + ViewConfiguration.getScrollBarFadeDuration() + 1500L,
        )
        assertFalse(thumbVisible())
    }

    @Test fun draggingTheListThumbReachesBothEnds() {
        val state = LazyListState()
        val motion = mutableListOf<Float>()
        render(state, onDrag = { motion += it }) {
            LazyColumn(Modifier.fillMaxSize(), state = state) {
                items(100) { Box(Modifier.fillMaxWidth().height(56.dp)) }
            }
        }

        revealThumb()
        val normal = requireNotNull(thumbInkBounds())
        assertEquals(58 * compose.density.density, normal.height.toFloat(), 3f)
        grabThumb()
        val grabbed = requireNotNull(thumbInkBounds())
        assertEquals(8 * compose.density.density, grabbed.width.toFloat(), 1f)
        compose.runOnIdle { assertEquals(ScrollbarGripFeedback, shadowOf(host).lastHapticFeedbackPerformed()) }
        assertEquals(70 * compose.density.density, grabbed.height.toFloat(), 2f)
        assertEquals(normal.center.y.toFloat(), grabbed.center.y.toFloat(), 1f)
        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            moveTo(Offset(width - 12.dp.toPx(), height - 2.dp.toPx()))
            up()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertFalse("Dragging the thumb to the end should leave no content below", state.canScrollForward)
            assertEquals(99, state.layoutInfo.visibleItemsInfo.last().index)
            assertTrue("Report forward travel to the home controls", motion.sum() > 0f)
            motion.clear()
        }

        grabThumb()
        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            moveTo(Offset(width - 12.dp.toPx(), 2.dp.toPx()))
            up()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertFalse("Dragging the thumb back should leave no content above", state.canScrollBackward)
            assertEquals(0, state.firstVisibleItemIndex)
            assertEquals(0, state.firstVisibleItemScrollOffset)
            assertTrue("Report backward travel to the home controls", motion.sum() < 0f)
        }
    }

    @Test fun aQuickDragMovesTheGridThumbWithoutWaiting() {
        val state = LazyGridState()
        var travel = 0f
        render(state, onDrag = { travel += it }) {
            LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize(), state = state) {
                items(180) { Box(Modifier.fillMaxWidth().height(72.dp)) }
            }
        }

        revealThumb()
        val centerY = requireNotNull(thumbInkBounds()).center.y.toFloat()
        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            val x = width - 12.dp.toPx()
            swipe(Offset(x, centerY), Offset(x, height / 2f), durationMillis = 180)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertTrue("Dragging the thumb should move away from the first visible screen", state.firstVisibleItemIndex > 24)
            assertTrue("Dragging halfway should leave content below", state.canScrollForward)
            assertTrue("Report the consumed distance in pixels", travel > state.layoutInfo.viewportSize.height)
        }
    }

    @Test fun tappingTheTrackAwayFromTheThumbReachesTheContent() {
        val state = LazyListState()
        var clicks = 0
        render(state, onClick = { clicks++ }) {
            LazyColumn(Modifier.fillMaxSize(), state = state) {
                items(100) { Box(Modifier.fillMaxWidth().height(56.dp)) }
            }
        }

        revealThumb()
        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            click(Offset(width - 12.dp.toPx(), height / 2f))
        }
        compose.runOnIdle {
            assertEquals(1, clicks)
            assertEquals(0, state.firstVisibleItemIndex)
        }
    }

    private fun revealThumb() {
        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            swipe(center, center - Offset(0f, 56.dp.toPx()), durationMillis = 500)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(208)
        assertTrue("A vertical drag should reveal the thumb", thumbVisible())
    }

    private fun grabThumb() {
        val centerY = requireNotNull(thumbInkBounds()).center.y.toFloat()
        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            down(Offset(width - 30.dp.toPx(), centerY))
        }
        compose.mainClock.advanceTimeBy(160L)
    }

    private fun thumbVisible(): Boolean = thumbInkBounds() != null

    private fun thumbInkBounds(): IntRect? {
        val bounds = compose.onNodeWithTag("scrollbar-viewport").fetchSemanticsNode().boundsInRoot
        val pixels = compose.runOnIdle { host.renderPixels(bounds) }
        var left = pixels.width
        var right = 0
        var top = pixels.height
        var bottom = 0
        for (x in pixels.width * 9 / 10 until pixels.width) {
            for (y in 0 until pixels.height) if (pixels[x, y] != Color.White) {
                left = minOf(left, x)
                right = maxOf(right, x + 1)
                top = minOf(top, y)
                bottom = maxOf(bottom, y + 1)
            }
        }
        return if (left < right && top < bottom) IntRect(left, top, right, bottom) else null
    }

    private fun render(
        state: ScrollableState,
        onClick: () -> Unit = {},
        onDrag: (Float) -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        compose.setContent {
            host = LocalView.current
            VideoLibTheme {
                Box(Modifier.size(320.dp, 560.dp).background(Color.White).testTag("scrollbar-viewport").clickable(onClick = onClick)) {
                    content()
                    OneUiPageScrollbar(state, header, onDrag = onDrag)
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }
}
