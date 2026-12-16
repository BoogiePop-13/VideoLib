package com.local.videolib.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class LibraryScrollPositionTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var position: LibraryScrollPosition
    private var mode by mutableIntStateOf(2)
    private var entries by mutableStateOf((100L..169L).toList())
    private var headerHeight = 0

    @Before fun setUp() {
        compose.setContent {
            position = rememberLibraryScrollPosition()
            headerHeight = with(LocalDensity.current) { 72.dp.roundToPx() }
            Box(Modifier.fillMaxWidth().height(420.dp)) {
                val modifier = Modifier.fillMaxSize().testTag("media").then(position.trackMovement)
                if (mode == 2) {
                    LazyColumn(modifier, state = position.list) {
                        item { Spacer(Modifier.height(72.dp)) }
                        items(entries, key = { it }) { Spacer(Modifier.height(60.dp)) }
                    }
                } else {
                    LazyVerticalGrid(GridCells.Fixed(if (mode == 0) 3 else 2), modifier, state = position.gridFor(mode)) {
                        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(72.dp)) }
                        items(entries, key = { it }) { Spacer(Modifier.height(76.dp)) }
                    }
                }
            }
        }
    }

    @Test fun switchingThroughThreeModesKeepsTheSameItemEvenWhenItsRowStartsEarlier() {
        scrollListTo(122L)
        changeMode(0)
        assertGridContainsAnchorAtHeader(122L)
        changeMode(1)
        assertGridContainsAnchorAtHeader(122L)
        changeMode(2)
        compose.runOnIdle { assertEquals(122L, firstVisibleListId()) }
    }

    @Test fun scrollingInTheNewModeUpdatesTheSharedPosition() {
        scrollListTo(122L)
        changeMode(0)
        compose.onNodeWithTag("media").performTouchInput { swipeUp(durationMillis = 750) }
        val nextAnchor = compose.runOnIdle {
            position.gridFor(mode).layoutInfo.visibleItemsInfo
                .first { it.index > 0 && it.offset.y + it.size.height > headerHeight }.key
        }
        assertNotEquals(122L, nextAnchor)
        changeMode(2)
        compose.runOnIdle { assertEquals(nextAnchor, firstVisibleListId()) }
    }

    @Test fun aGridThatFitsOnScreenKeepsTheListAnchorForTheReturnTrip() {
        compose.runOnIdle { entries = (100L..109L).toList() }
        scrollListTo(104L)
        val anchor = compose.runOnIdle { firstVisibleListId() }
        assertNotEquals(100L, anchor)
        changeMode(0)
        compose.runOnIdle {
            assertFalse(position.gridFor(mode).canScrollForward)
            assertFalse(position.gridFor(mode).canScrollBackward)
        }
        changeMode(2)
        compose.runOnIdle { assertEquals(anchor, firstVisibleListId()) }
    }

    @Test fun changingVisibilityUsesTheItemKeyAfterTheContentsAreReordered() {
        scrollListTo(122L)
        changeMode(0)
        compose.runOnIdle {
            entries = entries.toMutableList().apply { remove(122L); add(36, 122L) }
            position.changeView(mode, 2, headerHeight, entries) { it }
            mode = 2
        }
        compose.runOnIdle { assertEquals(122L, firstVisibleListId()) }
    }

    private fun scrollListTo(id: Long) {
        compose.runOnIdle { position.list.requestScrollToItem(entries.indexOf(id) + 1, -headerHeight) }
        compose.waitForIdle()
    }

    private fun changeMode(target: Int) {
        compose.runOnIdle {
            position.changeView(mode, target, headerHeight, entries) { it }
            mode = target
        }
        compose.waitForIdle()
    }

    private fun firstVisibleListId(): Long = position.list.layoutInfo.visibleItemsInfo
        .first { it.index > 0 && it.offset + it.size > headerHeight }.key as Long

    private fun assertGridContainsAnchorAtHeader(id: Long) {
        compose.runOnIdle {
            val anchor = position.gridFor(mode).layoutInfo.visibleItemsInfo.first { it.key == id }
            assertEquals(headerHeight, anchor.offset.y)
            assertTrue(anchor.offset.y < position.gridFor(mode).layoutInfo.viewportEndOffset)
        }
    }
}
