package com.local.videolib.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.core.view.descendants
import androidx.lifecycle.ViewModelProvider
import com.local.videolib.data.PrefsStore
import com.local.videolib.ui.LibraryViewModel
import com.local.videolib.ui.rememberLibraryPagerState
import com.local.videolib.ui.theme.VideoLibTheme
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryTabPillTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var pager: PagerState
    private var parentCompositions = 0
    private var launch by mutableIntStateOf(0)
    private var showPill by mutableStateOf(true)

    @Before fun composeLibraryTabs() {
        val provider = compose.runOnUiThread { ViewModelProvider(compose.activity) }
        compose.setContent {
            VideoLibTheme {
                pager = key(launch) {
                    val library = remember { provider.get("launch-$launch", LibraryViewModel::class.java) }
                    rememberLibraryPagerState(library)
                }
                val scope = rememberCoroutineScope()
                val current by remember(pager) { derivedStateOf { pager.currentPage } }
                SideEffect { parentCompositions++ }
                OneUiCollapsingPage(if (current == 0) "视频" else "文件夹", "", "library", { 0 },
                    onBack = null, hazeState = rememberHazeState(), actions = {}) { header, _ ->
                    Box(Modifier.fillMaxSize()) {
                        HorizontalPager(pager, modifier = Modifier.fillMaxSize().testTag("library-pager"),
                            beyondViewportPageCount = 1) { page ->
                            Column {
                                OneUiHeaderSpacer(header)
                                Text("页面内容 $page")
                            }
                        }
                        if (showPill) LibraryTabPill(pager,
                            onSelect = { page -> scope.launch { pager.animateScrollToPage(page) } },
                            modifier = Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    @Test fun newLibraryLaunchRestoresTheLastTabAfterTapsAndSwipes() {
        compose.mainClock.autoAdvance = true
        assertEquals(0, compose.runOnIdle { pager.settledPage })
        compose.onNodeWithTag("library-tab-1").performClick()
        compose.waitForIdle()
        assertEquals(1, compose.runOnIdle { pager.settledPage })
        compose.runOnIdle { launch++ }
        compose.waitForIdle()
        assertEquals("A fresh library should open on folders", 1, compose.runOnIdle { pager.currentPage })
        compose.onNodeWithTag("library-pager").performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(0, compose.runOnIdle { pager.settledPage })
        compose.runOnIdle { launch++ }
        compose.waitForIdle()
        assertEquals("A fresh library should follow a swipe back to videos", 0, compose.runOnIdle { pager.currentPage })
    }

    @Test fun draggingBeyondTheMiddleDoesNotSaveAnUnfinishedSwitch() {
        val prefs = PrefsStore(compose.activity)
        val area = compose.onNodeWithTag("library-pager")
        area.performTouchInput {
            down(Offset(width * 0.9f, height * 0.5f))
            moveTo(Offset(width * 0.15f, height * 0.5f), delayMillis = 120)
        }
        compose.mainClock.advanceTimeBy(64)
        compose.runOnIdle {
            assertEquals(1, pager.currentPage)
            assertEquals(0, pager.settledPage)
            assertEquals(0, prefs.lastLibraryTab)
        }
        area.performTouchInput {
            moveTo(Offset(width * 0.9f, height * 0.5f), delayMillis = 120)
            up()
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(0, compose.runOnIdle { pager.settledPage })
        assertEquals(0, prefs.lastLibraryTab)
    }

    @Test fun indicatorFollowsThePageOnEveryAnimationFrame() {
        compose.onNodeWithTag("library-tab-1").performClick()
        var maximumError = 0f
        repeat(18) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            maximumError = maxOf(maximumError, alignmentError())
        }
        println("maximum_indicator_page_progress_error=$maximumError")
        assertTrue("The indicator must follow the pager within 2% of a tab width", maximumError < 0.02f)
    }

    @Test fun draggingThePageMovesTheIndicatorWithTheFinger() {
        compose.onNodeWithTag("library-pager").performTouchInput {
            down(Offset(width * 0.8f, height * 0.5f))
            moveTo(Offset(width * 0.45f, height * 0.5f), delayMillis = 80)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        val error = alignmentError()
        compose.onNodeWithTag("library-pager").performTouchInput { up() }
        assertTrue(error < 0.02f)
    }

    @Test fun rapidReverseReturnsCompletelyToTheFirstPage() {
        compose.onNodeWithTag("library-tab-1").performClick()
        compose.mainClock.advanceTimeBy(32)
        compose.runOnIdle {
            assertEquals(0, pager.currentPage)
            assertTrue(pager.currentPageOffsetFraction > 0f)
        }
        compose.onNodeWithTag("library-tab-0").performClick()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(0, pager.settledPage)
            assertEquals(0f, pager.currentPageOffsetFraction, 0.001f)
        }
        assertTrue(alignmentError() < 0.02f)
    }

    @Test fun horizontalSwitchKeepsTheExpandedHeaderHeight() {
        val host = compose.activity.window.decorView.let { it as ViewGroup }
            .descendants.filterIsInstance<OneUiCollapsingPageView>().single()
        compose.runOnIdle { host.root.setExpanded(true, false) }
        compose.waitForIdle()
        val before = compose.runOnIdle { host.headerHeightPx.intValue }
        compose.onNodeWithTag("library-tab-1").performClick()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(before, host.headerHeightPx.intValue) }
    }

    @Test fun switchCompletesWhileTheBottomControlsChange() {
        compose.onNodeWithTag("library-tab-1").performClick()
        compose.mainClock.advanceTimeBy(48)
        compose.runOnIdle { showPill = false }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(1, pager.settledPage)
            assertEquals(0f, pager.currentPageOffsetFraction, 0.001f)
        }
    }

    @Test fun animationFramesDoNotRecomposeTheWholePage() {
        val before = parentCompositions
        compose.onNodeWithTag("library-tab-1").performClick()
        repeat(18) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
        val count = parentCompositions - before
        println("parent_compositions_during_18_animation_frames=$count")
        assertTrue("Only a current-page change should update the outer page", count <= 2)
    }

    private fun alignmentError(): Float {
        val first = compose.onNodeWithTag("library-tab-0").fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithTag("library-tab-1").fetchSemanticsNode().boundsInRoot
        val indicator = compose.onNodeWithTag("library-tab-indicator").fetchSemanticsNode().boundsInRoot
        val visualProgress = (indicator.left - first.left) / (second.left - first.left)
        val pageProgress = compose.runOnIdle { pager.currentPage + pager.currentPageOffsetFraction }
        return abs(visualProgress - pageProgress)
    }
}
