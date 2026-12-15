package com.local.videolib.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.theme.VideoLibTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OneUiPageScrollbarComposeTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private val header = mutableIntStateOf(0)
    private var trackBottomPadding = 0f

    @Test fun draggingTheListThumbReachesBothEnds() {
        val state = LazyListState()
        render(state) {
            LazyColumn(Modifier.fillMaxSize(), state = state) {
                items(100) { Box(Modifier.fillMaxWidth().height(56.dp)) }
            }
        }

        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            val x = width - 12.dp.toPx()
            swipe(Offset(x, 22.dp.toPx()), Offset(x, height - 2.dp.toPx()), durationMillis = 180)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertFalse("Dragging the thumb to the end should leave no content below", state.canScrollForward)
            assertEquals(99, state.layoutInfo.visibleItemsInfo.last().index)
        }

        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            val x = width - 12.dp.toPx()
            val y = height - trackBottomPadding - 22.dp.toPx()
            swipe(Offset(x, y), Offset(x, 2.dp.toPx()), durationMillis = 180)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertFalse("Dragging the thumb back should leave no content above", state.canScrollBackward)
            assertEquals(0, state.firstVisibleItemIndex)
            assertEquals(0, state.firstVisibleItemScrollOffset)
        }
    }

    @Test fun draggingTheGridThumbMovesToTheMiddleOfTheGrid() {
        val state = LazyGridState()
        render(state) {
            LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize(), state = state) {
                items(180) { Box(Modifier.fillMaxWidth().height(72.dp)) }
            }
        }

        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            val x = width - 12.dp.toPx()
            swipe(Offset(x, 22.dp.toPx()), Offset(x, height / 2f), durationMillis = 180)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            assertTrue("Dragging the thumb should move away from the first visible screen", state.firstVisibleItemIndex > 24)
            assertTrue("Dragging halfway should leave content below", state.canScrollForward)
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

        compose.onNodeWithTag("scrollbar-viewport").performTouchInput {
            click(Offset(width - 12.dp.toPx(), height / 2f))
        }
        compose.runOnIdle {
            assertEquals(1, clicks)
            assertEquals(0, state.firstVisibleItemIndex)
        }
    }

    private fun render(
        state: ScrollableState,
        onClick: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        compose.setContent {
            VideoLibTheme {
                val density = LocalDensity.current
                val bottomInset = WindowInsets.navigationBars.getBottom(density)
                val bottomPadding = with(density) { 24.dp.toPx() + if (bottomInset > 0) 12.dp.toPx() else 0f }
                SideEffect { trackBottomPadding = bottomInset + bottomPadding }
                Box(Modifier.size(320.dp, 560.dp).testTag("scrollbar-viewport").clickable(onClick = onClick)) {
                    content()
                    OneUiPageScrollbar(state, header)
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }
}
