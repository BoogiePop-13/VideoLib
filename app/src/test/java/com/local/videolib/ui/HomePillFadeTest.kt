package com.local.videolib.ui

import android.view.View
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import org.junit.Assert.*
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
class HomePillFadeTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private val list = LazyListState()
    private val grid = LazyGridState()
    private var pane by mutableStateOf<ScrollableState?>(list)
    private lateinit var host: View
    private var fade: HomePillFade? = null
    private var toolClicks = 0
    private var pageClicks = 0
    private var compositions = 0

    @Before fun showPage() {
        compose.setContent {
            host = LocalView.current
            val current = rememberHomePillFade(pane)
            SideEffect {
                fade = current
                compositions++
            }
            Box(Modifier.size(320.dp, 560.dp).background(Color.White).testTag("home")) {
                val media = Modifier.fillMaxSize()
                    .then(if (current == null) Modifier else Modifier.nestedScroll(current))
                    .clickable { pageClicks++ }
                if (pane === grid) {
                    LazyVerticalGrid(GridCells.Fixed(3), media, state = grid) {
                        items(300) { Box(Modifier.fillMaxWidth().height(100.dp)) }
                    }
                } else {
                    LazyColumn(media, state = list) {
                        items(300) { Box(Modifier.fillMaxWidth().height(60.dp)) }
                    }
                }
                for ((tag, alignment) in listOf("tools" to Alignment.TopCenter, "tabs" to Alignment.BottomCenter)) {
                    Box(Modifier.align(alignment).homePillFade(current)) {
                        Box(Modifier.size(116.dp, 48.dp).testTag(tag).background(Color.Black)
                            .clickable { toolClicks++ })
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    @Test fun bothPillsFadeAtTheSamePositionAndLetTouchesThroughWhenHidden() {
        val tools = compose.onNodeWithTag("tools").getUnclippedBoundsInRoot()
        val tabs = compose.onNodeWithTag("tabs").getUnclippedBoundsInRoot()
        // Allow the first host draw and theme bindings to settle before counting invalidations.
        shade()
        compose.mainClock.advanceTimeBy(96)
        compose.waitForIdle()
        val before = compositions
        drive(-18f, 8)
        val middle = shade()
        assertTrue("Expected a partial fade, observed $middle", middle in 0.05f..0.95f)
        assertEquals(tools, compose.onNodeWithTag("tools").getUnclippedBoundsInRoot())
        assertEquals(tabs, compose.onNodeWithTag("tabs").getUnclippedBoundsInRoot())
        drive(-18f, 18)
        assertEquals(1f, shade(), 0.01f)
        val after = compositions
        compose.onNodeWithTag("home").performTouchInput {
            click(Offset(center.x, height - 24.dp.toPx()))
        }
        compose.runOnIdle {
            assertEquals(0, toolClicks)
            assertEquals(1, pageClicks)
        }
        compose.mainClock.advanceTimeBy(650)
        assertEquals(0f, shade(), 0.01f)
        assertEquals("Opacity must not invalidate the whole page", before, after)
        assertEquals(tools, compose.onNodeWithTag("tools").getUnclippedBoundsInRoot())
        assertEquals(tabs, compose.onNodeWithTag("tabs").getUnclippedBoundsInRoot())
        compose.onNodeWithTag("home").performTouchInput { click(Offset(center.x, 24.dp.toPx())) }
        compose.runOnIdle { assertEquals(1, toolClicks) }
    }

    @Test fun inertiaStaysHiddenAndRestoresBeforeStoppingInEitherDirection() {
        for (direction in listOf(-1f, 1f)) {
            drive(14f * direction, 9)
            drive(25f * direction, 22, NestedScrollSource.SideEffect)
            assertEquals(0f, alpha(), 0.01f)
            drive(3f * direction, 9, NestedScrollSource.SideEffect)
            assertTrue("Restore while still coasting", alpha() in 0.05f..0.95f)
            drive(1f * direction, 20, NestedScrollSource.SideEffect)
            assertEquals(1f, alpha(), 0.01f)
        }
    }

    @Test fun smallNudgesHorizontalSwipesAndRestoringAListDoNotHideControls() {
        drive(1f, 8)
        compose.mainClock.advanceTimeBy(96)
        assertEquals(1f, alpha(), 0f)
        compose.runOnIdle {
            list.requestScrollToItem(72)
            val scroll = requireNotNull(fade)
            assertEquals(Offset.Zero, scroll.onPostScroll(
                Offset(500f, 0f), Offset(0f, -130f), NestedScrollSource.UserInput,
            ))
        }
        compose.mainClock.advanceTimeBy(160)
        assertEquals(1f, alpha(), 0f)
        drive(1f, 35)
        assertEquals(1f, alpha(), 0f)
    }

    @Test fun switchingPagesOrDisablingTheEffectDoesNotCarryAHiddenPillOver() {
        drive(-18f, 24)
        assertEquals(0f, alpha(), 0.01f)
        compose.runOnIdle { pane = grid }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(48)
        assertEquals(1f, alpha(), 0f)
        drive(-18f, 24)
        assertEquals(0f, alpha(), 0.01f)
        compose.runOnIdle { pane = null }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(48)
        assertNull(fade)
        assertEquals(0f, shade(), 0.01f)
    }

    @Test fun holdingStillAfterAVerticalDragRestoresListAndGridWithoutLiftingTheFinger() {
        for (next in listOf(list, grid)) {
            compose.runOnIdle { pane = next }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(48)
            val page = compose.onNodeWithTag("home")
            page.performTouchInput { down(Offset(center.x, height * 0.85f)) }
            repeat(24) {
                page.performTouchInput { moveBy(Offset(0f, -13.dp.toPx()), delayMillis = 16L) }
                compose.mainClock.advanceTimeByFrame()
            }
            assertTrue(next.isScrollInProgress)
            assertEquals(0f, alpha(), 0.03f)
            compose.mainClock.advanceTimeBy(650)
            assertEquals(1f, alpha(), 0.01f)
            page.performTouchInput { cancel() }
        }
    }

    @Test fun aRealFlingFadesBackInDuringItsSlowTail() {
        compose.onNodeWithTag("home").performTouchInput {
            swipe(Offset(center.x, height * 0.90f), Offset(center.x, height * 0.1f), durationMillis = 120)
        }
        var hiddenWhileMoving = false
        var restoringWhileMoving = false
        var frame = 0
        do {
            compose.mainClock.advanceTimeByFrame()
            val opacity = alpha()
            if (list.isScrollInProgress && opacity < 0.01f) hiddenWhileMoving = true
            if (hiddenWhileMoving && list.isScrollInProgress && opacity > 0.1f) restoringWhileMoving = true
            frame++
        } while (frame < 150 && (frame < 12 || list.isScrollInProgress))
        assertTrue("Fling must keep both pills hidden", hiddenWhileMoving)
        assertTrue("Opacity must start rising before the last frame of the fling", restoringWhileMoving)
        compose.mainClock.advanceTimeBy(450)
        assertEquals(1f, alpha(), 0f)
    }

    @Test fun aSecondSwipeReversesThePartialFadeWithoutJumping() {
        drive(-12f, 22)
        compose.mainClock.advanceTimeBy(124)
        val partial = alpha()
        assertTrue(partial in 0.01f..0.99f)
        drive(18f, 1)
        assertTrue(abs(alpha() - partial) < 0.25f)
        drive(18f, 20)
        assertEquals(0f, alpha(), 0.01f)
    }

    private fun drive(dy: Float, steps: Int, source: NestedScrollSource = NestedScrollSource.UserInput) {
        repeat(steps) {
            compose.runOnUiThread {
                assertEquals(Offset.Zero, requireNotNull(fade).onPostScroll(Offset(0f, dy), Offset.Zero, source))
            }
            compose.mainClock.advanceTimeByFrame()
        }
        compose.waitForIdle()
    }

    private fun alpha() = compose.runOnIdle { requireNotNull(fade).alpha }

    private fun shade(): Float {
        val bounds = compose.onNodeWithTag("home").fetchSemanticsNode().boundsInRoot
        val frame = compose.runOnIdle { host.renderPixels(bounds) }
        val top = frame[frame.width / 2, 24].red
        val bottom = frame[frame.width / 2, frame.height - 24].red
        assertEquals("Both layers must have the same opacity", top, bottom, 0.01f)
        return top
    }
}
