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
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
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
            Box(Modifier.size(320.dp, 560.dp).background(Color.White).testTag("home")
                .restoreHomePillsOnTouch(current)) {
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
        release()
        drive(-18f, 14)
        val middle = shade()
        assertTrue("Expected a partial fade, observed $middle", middle in 0.05f..0.95f)
        assertEquals(tools, compose.onNodeWithTag("tools").getUnclippedBoundsInRoot())
        assertEquals(tabs, compose.onNodeWithTag("tabs").getUnclippedBoundsInRoot())
        drive(-18f, 24)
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

    @Test fun inertiaStaysHiddenUntilStoppingInEitherDirection() {
        compose.runOnIdle { list.requestScrollToItem(120) }
        compose.mainClock.advanceTimeBy(64)
        for (direction in listOf(-1f, 1f)) {
            drive(14f * direction, 9, NestedScrollSource.UserInput)
            assertEquals(1f, alpha(), 0f)
            release(3000f * direction)
            drive(25f * direction, 38)
            assertEquals(0f, alpha(), 0.01f)
            drive(3f * direction, 14)
            drive(0.2f * direction, 24)
            assertEquals("The slow tail is still moving", 0f, alpha(), 0f)
            finishFling()
            compose.mainClock.advanceTimeBy(256)
            assertTrue("Fade-in starts after stopping", alpha() in 0.40f..0.60f)
            compose.mainClock.advanceTimeBy(288)
            assertEquals(1f, alpha(), 0f)
        }
    }

    @Test fun smallNudgesHorizontalSwipesAndRestoringAListDoNotHideControls() {
        drive(1f, 8, NestedScrollSource.UserInput)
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
        drive(18f, 35)
        assertEquals(1f, alpha(), 0f)
    }

    @Test fun releasingWithoutEnoughInertiaNeverDimsEitherPill() {
        drive(-22f, 24, NestedScrollSource.UserInput)
        assertEquals(1f, alpha(), 0f)
        release(0f)
        compose.mainClock.advanceTimeBy(160)
        assertEquals(1f, alpha(), 0f)
        release(-150f)
        drive(-2f, 24)
        assertEquals(1f, alpha(), 0f)
        // A fast release at the edge has no consumed motion.
        release(-2500f)
        drive(0f, 12)
        assertEquals(1f, alpha(), 0f)
    }

    @Test fun hittingTheEdgeStopsTheFadeBeforeTheNextSpeedSample() {
        release()
        drive(-20f, 38)
        assertEquals(0f, alpha(), 0.01f)
        compose.runOnUiThread {
            val result = runBlocking {
                requireNotNull(fade).onPostFling(Velocity(0f, -1100f), Velocity(0f, -700f))
            }
            assertEquals(Velocity.Zero, result)
        }
        // No release means subsequent programmatic movement cannot re-arm the effect.
        drive(-18f, 34)
        assertEquals(1f, alpha(), 0.01f)
    }

    @Test fun fullFadesUseFiveHundredMillisecondsInBothDirections() {
        assertEquals(500, HomePillFadeSpec.durationMillis)
        // The simulated 16 ms display presents the 500 ms endpoint on its next frame.
        release()
        // Four 16 ms frames cover velocity sampling and the animation's first frame.
        drive(-24f, 4)
        assertEquals(1f, alpha(), 0f)
        drive(-24f, 15)
        val after240ms = alpha()
        assertEquals(0.53f, after240ms, 0.03f)
        drive(-24f, 16)
        assertTrue("Fade-out should still be running at 496 ms", alpha() > 0f)
        compose.mainClock.advanceTimeByFrame()
        assertEquals("Fade-out should be complete on the first frame after 500 ms", 0f, alpha(), 0f)

        finishFling()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(240)
        assertEquals("Both fades use the same easing", 1f - after240ms, alpha(), 0.001f)
        compose.mainClock.advanceTimeBy(256)
        assertTrue("Fade-in should still be running at 496 ms", alpha() < 1f)
        compose.mainClock.advanceTimeByFrame()
        assertEquals("Fade-in should be complete on the first frame after 500 ms", 1f, alpha(), 0f)
    }

    @Test fun fadeOutIsGradualAndStopsOnNewUserInput() {
        release()
        drive(-24f, 19)
        val midway = alpha()
        assertTrue("Keep a visible mid-fade after 304 ms, got $midway", midway in 0.40f..0.80f)
        drive(20f, 34, NestedScrollSource.UserInput)
        assertEquals(1f, alpha(), 0.001f)
        drive(-16f, 28)
        assertEquals("No new release after interruption", 1f, alpha(), 0.001f)
    }

    @Test fun switchingPagesOrDisablingTheEffectDoesNotCarryAHiddenPillOver() {
        release()
        drive(-18f, 38)
        assertEquals(0f, alpha(), 0.01f)
        compose.runOnIdle { pane = grid }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(48)
        assertEquals(1f, alpha(), 0f)
        release()
        drive(-18f, 38)
        assertEquals(0f, alpha(), 0.01f)
        compose.runOnIdle { pane = null }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(48)
        assertNull(fade)
        assertEquals(0f, shade(), 0.01f)
    }

    @Test fun draggingAndHoldingOnListsAndGridsKeepsBothPillsFullyVisible() {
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
            assertEquals(1f, alpha(), 0f)
            compose.mainClock.advanceTimeBy(650)
            assertEquals(1f, alpha(), 0.01f)
            page.performTouchInput {
                advanceEventTime(650)
                moveBy(Offset.Zero)
                up()
            }
            compose.mainClock.advanceTimeBy(176)
            assertEquals("A stationary release must not flash", 1f, alpha(), 0f)
        }
    }

    @Test fun ordinaryFlingsEitherStayVisibleOrCompleteTheFade() {
        val durationsMs = listOf(640L, 400L, 320L, 256L, 224L, 208L, 192L, 176L, 160L, 128L)
        val minima = durationsMs.map { duration ->
            lowestOpacityDuringFling(duration, startIndex = 120)
        }
        assertEquals("Short flings should leave both pills visible", 1f, minima.first(), 0f)
        assertEquals("Long flings should still hide both pills", 0f, minima.last(), 0f)
        assertTrue("Partial fades at the threshold: $minima", minima.all { it == 1f || it == 0f })
        assertTrue("Higher speeds should not turn the effect back off", minima.zipWithNext().all { (a, b) -> a >= b })
    }

    @Test fun fastFlingsTooCloseToEitherEndDoNotFlash() {
        val end = lowestOpacityDuringFling(128L, startIndex = 274)
        val start = lowestOpacityDuringFling(128L, startIndex = 17, reverse = true)
        assertEquals("Near the end", 1f, end, 0f)
        assertEquals("Near the start", 1f, start, 0f)
    }

    @Test
    @Config(qualifiers = "w412dp-h892dp-port-xhdpi")
    fun gridAtHigherDensityAlsoChecksBothDirectionsAndRemainingSpace() {
        compose.runOnIdle { pane = grid }
        compose.mainClock.advanceTimeBy(64L)
        assertEquals(1f, lowestOpacityDuringFling(320L, startIndex = 120, reverse = true), 0f)
        assertEquals(0f, lowestOpacityDuringFling(144L, startIndex = 120, reverse = true), 0f)
        assertEquals(1f, lowestOpacityDuringFling(128L, startIndex = 30, reverse = true), 0f)
        assertEquals(1f, lowestOpacityDuringFling(128L, startIndex = 252), 0f)
    }

    private fun lowestOpacityDuringFling(durationMs: Long, startIndex: Int, reverse: Boolean = false): Float {
        val current = requireNotNull(pane)
        compose.runOnIdle {
            if (current === grid) grid.requestScrollToItem(startIndex) else list.requestScrollToItem(startIndex)
        }
        compose.mainClock.advanceTimeBy(64L)
        compose.onNodeWithTag("home").performTouchInput {
            val offset = Offset(0f, if (reverse) -200.dp.toPx() else 200.dp.toPx())
            swipe(center + offset, center - offset, durationMillis = durationMs)
        }
        var lowest = 1f
        var frame = 0
        do {
            compose.mainClock.advanceTimeBy(32L)
            val value = alpha()
            if (lowest == 0f && current.isScrollInProgress) {
                assertEquals("Controls reappeared while scrolling", 0f, value, 0f)
            }
            lowest = minOf(lowest, value)
            frame++
        } while (frame < 96 && (frame < 12 || current.isScrollInProgress))
        compose.mainClock.advanceTimeBy(560L)
        assertEquals("Both controls should return when idle", 1f, alpha(), 0f)
        return lowest
    }

    @Test fun aRealFlingStaysHiddenThroughItsLastMovingFrame() {
        compose.onNodeWithTag("home").performTouchInput {
            swipe(Offset(center.x, height * 0.90f), Offset(center.x, height * 0.1f), durationMillis = 120)
        }
        var hiddenWhileMoving = false
        var tailFrames = 0
        var frame = 0
        do {
            compose.mainClock.advanceTimeByFrame()
            val opacity = alpha()
            if (list.isScrollInProgress && opacity == 0f) hiddenWhileMoving = true
            if (hiddenWhileMoving && list.isScrollInProgress) {
                tailFrames++
                assertEquals("Frame $frame is still in motion", 0f, opacity, 0f)
            }
            frame++
        } while (frame < 150 && (frame < 12 || list.isScrollInProgress))
        assertTrue("Fling must keep both pills hidden", hiddenWhileMoving)
        assertTrue("Exercise the slow tail", tailFrames > 5)
        assertFalse(list.isScrollInProgress)
        assertEquals("No head start on the first idle frame", 0f, alpha(), 0.001f)
        compose.mainClock.advanceTimeBy(256)
        assertTrue("Fade-in should start immediately after stopping", alpha() in 0.40f..0.60f)
        compose.mainClock.advanceTimeBy(288)
        assertEquals(1f, alpha(), 0f)
    }

    @Test fun cancellingMotionWithoutAnotherTouchRestoresTheControls() {
        compose.onNodeWithTag("home").performTouchInput {
            swipe(Offset(center.x, height * 0.90f), Offset(center.x, height * 0.1f), durationMillis = 120)
        }
        compose.mainClock.advanceTimeBy(608)
        assertTrue(list.isScrollInProgress)
        assertEquals(0f, alpha(), 0f)
        compose.runOnIdle { list.requestScrollToItem(48) }
        compose.mainClock.advanceTimeBy(560)
        assertFalse(list.isScrollInProgress)
        assertEquals("A cancelled fling must not leave the controls hidden", 1f, alpha(), 0f)
    }

    @Test fun aSecondSwipeReversesThePartialFadeWithoutJumping() {
        compose.runOnIdle { list.requestScrollToItem(120) }
        compose.mainClock.advanceTimeBy(64)
        release()
        drive(-12f, 38)
        finishFling()
        compose.mainClock.advanceTimeBy(232)
        val partial = alpha()
        assertTrue(partial in 0.01f..0.99f)
        release(3000f)
        drive(18f, 1)
        assertTrue(abs(alpha() - partial) < 0.25f)
        drive(18f, 38)
        assertEquals(0f, alpha(), 0.01f)
    }

    private fun finishFling() {
        compose.runOnUiThread {
            val consumed = runBlocking { requireNotNull(fade).onPostFling(Velocity.Zero, Velocity.Zero) }
            assertEquals(Velocity.Zero, consumed)
        }
    }

    private fun release(velocity: Float = -3000f) {
        compose.runOnUiThread {
            val consumed = runBlocking { requireNotNull(fade).onPreFling(Velocity(0f, velocity)) }
            assertEquals(Velocity.Zero, consumed)
        }
    }

    private fun drive(dy: Float, steps: Int, source: NestedScrollSource = NestedScrollSource.SideEffect) {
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
