package com.local.videolib.ui.components

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.descendants
import com.local.videolib.R
import com.local.videolib.ui.theme.VideoLibTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OneUiCollapsingPageComposeTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var owner: View
    private var firstRowTop = Float.NaN
    private var bottomPillBottom = Float.NaN
    private var actionClicks = 0
    private var toolbarOverlap = Float.NaN
    private var empty by mutableStateOf(false)
    private var coveredPage by mutableStateOf(false)

    @Before fun composeMediaPage() {
        compose.setContent {
            VideoLibTheme {
                owner = LocalView.current
                val list = rememberLazyListState()
                val haze = rememberHazeState()
                PillMenuOverlayHost {
                    OneUiCollapsingPage("视频", "30 个视频", "videos",
                        { if (list.firstVisibleItemIndex > 0) Int.MAX_VALUE else list.firstVisibleItemScrollOffset },
                        onBack = {},
                        hazeState = haze,
                        scrollState = list,
                        hasExpandedCover = coveredPage,
                        actions = { headerOverlap ->
                            val overlap = headerOverlap()
                            SideEffect { toolbarOverlap = overlap }
                            val height = dimensionResource(R.dimen.settings_back_diameter)
                            LibraryPillSurface(haze, ContinuousRoundedShape(height / 2),
                                Modifier.width(116.dp).height(height).testTag("toolbar-pill"), shadowElevation = 0.dp) {
                                Box(Modifier.fillMaxSize().clickable { actionClicks++ }, contentAlignment = Alignment.Center) {
                                    Text("更多")
                                }
                            }
                        },
                    ) { header, _ ->
                        Box(Modifier.fillMaxSize().testTag("media-content")) {
                            if (empty) {
                                OneUiEmptyContent(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                                    Text("没有找到视频")
                                }
                            } else {
                                LazyColumn(Modifier.fillMaxSize().testTag("media-list").hazeSource(haze)
                                    .background(MaterialTheme.colorScheme.surface), state = list) {
                                    item { OneUiHeaderSpacer(header) }
                                    items(30) { index ->
                                        Box(Modifier.fillMaxWidth().height(72.dp).onGloballyPositioned {
                                            if (index == 0) firstRowTop = it.positionInWindow().y
                                        }) { Text("视频 $index") }
                                    }
                                }
                            }
                            Box(Modifier.align(Alignment.BottomCenter).width(180.dp).height(56.dp)
                                .onGloballyPositioned { bottomPillBottom = it.positionInWindow().y + it.size.height }) {
                                Text("视频　文件夹")
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun firstContentClearsTheNativeHeaderAndToolbarGlassAcceptsClicks() {
        compose.onNodeWithTag("toolbar-pill").assertHeightIsEqualTo(48.dp)
        compose.runOnIdle {
            val host = pageHost()
            val position = IntArray(2)
            host.root.appBarLayout.getLocationInWindow(position)
            assertEquals((position[1] + host.root.appBarLayout.height).toFloat(), firstRowTop, 1f)
            val diameter = host.resources.getDimensionPixelSize(R.dimen.settings_back_diameter)
            assertEquals(diameter.toFloat(), host.glass.backBounds.height, 0.5f)
        }
        compose.onNodeWithText("更多").performClick()
        compose.runOnIdle { assertEquals(1, actionClicks) }
    }

    @Test fun composeListExpandsAndCollapsesTheNativeHeaderWithoutMovingTheBottomPill() {
        val initial = compose.runOnIdle { pageHost().headerHeightPx.intValue }
        val bottom = compose.runOnIdle { bottomPillBottom }
        dragBody(240f)
        compose.runOnIdle {
            assertTrue(pageHost().headerHeightPx.intValue > initial)
            assertEquals(bottom, bottomPillBottom, 1f)
        }
        dragBody(-300f)
        compose.runOnIdle {
            val bar = pageHost().root.appBarLayout
            assertEquals(-bar.totalScrollRange, bar.top)
            assertEquals(bottom, bottomPillBottom, 1f)
        }
    }

    @Test fun downwardDragFromScrolledContentRequiresANewPullAtTheTop() {
        val list = compose.onNodeWithTag("media-list")
        for (stepTime in listOf(50L, 8L)) {
            compose.runOnIdle { pageHost().root.setExpanded(false, false) }
            list.performScrollToIndex(3)
            val collapsed = compose.runOnIdle { pageHost().headerHeightPx.intValue }

            list.performTouchInput {
                down(Offset(width / 2f, height * 0.24f))
                repeat(12) {
                    moveBy(Offset(0f, height * 0.62f / 12), delayMillis = stepTime)
                }
            }
            compose.runOnIdle {
                assertEquals("The first drag should reach the top of the list", 0, pageHost().scrollPosition())
                assertEquals("Reaching the top must leave the app bar compact", collapsed, pageHost().headerHeightPx.intValue)
            }
            list.performTouchInput { up() }
            compose.runOnIdle { assertEquals(collapsed, pageHost().headerHeightPx.intValue) }

            dragBody(240f)
            compose.runOnIdle { assertTrue(pageHost().headerHeightPx.intValue > collapsed) }
        }
    }

    @Test fun toolbarActionsReceiveTheNativeContentOverlapProgress() {
        compose.runOnIdle { assertEquals(0f, toolbarOverlap, 0f) }
        compose.onNodeWithTag("media-list").performScrollToIndex(3)
        compose.runOnIdle { pageHost().root.viewTreeObserver.dispatchOnPreDraw() }
        compose.runOnIdle {
            assertTrue(toolbarOverlap > 0f)
            assertEquals(pageHost().glass.pillFraction, toolbarOverlap, 0f)
        }
        compose.onNodeWithTag("media-list").performScrollToIndex(0)
        compose.runOnIdle { pageHost().root.viewTreeObserver.dispatchOnPreDraw() }
        compose.runOnIdle { assertEquals(0f, toolbarOverlap, 0f) }
    }

    @Test fun emptyContentStillAllowsPullingDownTheLargeTitle() {
        compose.runOnIdle { empty = true }
        compose.waitForIdle()
        val initial = compose.runOnIdle { pageHost().headerHeightPx.intValue }
        dragBody(240f)
        compose.runOnIdle { assertTrue(pageHost().headerHeightPx.intValue > initial) }
    }

    @Test fun grabbingFromAnExpandedCoverFoldsItBeforeSeekingTheList() {
        compose.runOnIdle { coveredPage = true }
        dragBody(-140f)
        compose.mainClock.autoAdvance = false
        val list = compose.onNodeWithTag("media-list")
        list.performScrollToIndex(0)
        compose.runOnIdle { pageHost().root.setExpanded(true, false) }
        compose.mainClock.advanceTimeBy(64L)

        compose.runOnIdle { assertEquals(1f, pageHost().glass.coverExpansion, 0f) }
        val thumb = compose.onNodeWithTag("page-scrollbar-thumb", useUnmergedTree = true)
        thumb.performTouchInput { down(center) }
        compose.runOnIdle {
            assertEquals(1f, pageHost().glass.coverExpansion, 0f)
            assertEquals(0, pageHost().scrollPosition())
            val overlay = pageHost().root.findViewById<ViewGroup>(R.id.settings_glass_container)
            assertEquals(ScrollbarGripFeedback, shadowOf(overlay.getChildAt(0)).lastHapticFeedbackPerformed())
        }
        thumb.performTouchInput {
            moveBy(Offset(0f, 200.dp.toPx()))
            up()
        }
        repeat(30) {
            compose.mainClock.advanceTimeByFrame()
            compose.runOnUiThread { shadowOf(Looper.getMainLooper()).idleFor(16L, TimeUnit.MILLISECONDS) }
            compose.runOnIdle {
                if (pageHost().glass.coverExpansion > 0f) assertEquals(0, pageHost().scrollPosition())
            }
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.runOnIdle {
            val host = pageHost()
            assertEquals(0f, host.glass.coverExpansion, 0f)
            assertTrue("The pending seek should move the list after collapse", host.scrollPosition() > 0)
        }
    }

    @Test fun systemBarInsetsReachTheNativeHeaderThroughCompose() {
        compose.runOnIdle {
            ViewCompat.dispatchApplyWindowInsets(owner.rootView, WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 28, 0, 24)).build())
        }
        compose.waitForIdle()
        compose.runOnIdle {
            val host = pageHost()
            assertEquals(28, host.root.paddingTop)
            val position = IntArray(2)
            host.root.appBarLayout.getLocationInWindow(position)
            assertEquals((position[1] + host.root.appBarLayout.height).toFloat(), firstRowTop, 1f)
        }
    }

    private fun pageHost(): OneUiCollapsingPageView = (owner.rootView as ViewGroup)
        .descendants.filterIsInstance<OneUiCollapsingPageView>().single()

    private fun dragBody(distance: Float) {
        val inset = compose.runOnIdle { pageHost().headerHeightPx.intValue }
        compose.onNodeWithTag("media-content").performTouchInput {
            val start = if (distance > 0) inset + 100f else height - 80f
            swipe(Offset(width / 2f, start), Offset(width / 2f, start + distance), 400)
        }
        compose.waitForIdle()
    }
}
