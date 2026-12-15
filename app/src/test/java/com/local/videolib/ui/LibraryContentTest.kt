package com.local.videolib.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.theme.VideoLibTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryContentTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()

    @Test fun partialGrantNoticeReservesSpaceAboveTheFirstRow() {
        var clicks = 0
        compose.setContent {
            VideoLibTheme {
                Column {
                    val header = with(LocalDensity.current) { 64.dp.roundToPx() }
                    LibraryListHeader(remember(header) { mutableIntStateOf(header) }) { clicks++ }
                    Box(Modifier.fillMaxWidth().height(56.dp).testTag("first-row"))
                }
            }
        }
        val action = compose.onNodeWithText("管理")
        val bounds = action.getUnclippedBoundsInRoot()
        assertTrue(bounds.top >= 64.dp)
        assertTrue(bounds.bottom <= compose.onNodeWithTag("first-row").getUnclippedBoundsInRoot().top)
        action.performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun fullAccessKeepsTheOriginalHeaderHeight() {
        compose.setContent {
            val height = with(LocalDensity.current) { 64.dp.roundToPx() }
            Column {
                LibraryListHeader(remember(height) { mutableIntStateOf(height) }, null)
                Box(Modifier.fillMaxWidth().height(56.dp).testTag("first-row"))
            }
        }
        assertEquals(64f, compose.onNodeWithTag("first-row").getUnclippedBoundsInRoot().top.value, 0.5f)
    }

    @Test fun resumeTrackOnlyReportsKnownDurationsWithPositiveProgress() {
        compose.setContent {
            Column {
                VideoResumeProgress(25_000, 100_000)
                VideoResumeProgress(25_000, 0)
                VideoResumeProgress(0, 100_000)
            }
        }
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo,
            ProgressBarRangeInfo(0.25f, 0f..1f)), useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            useUnmergedTree = true).assertCountEquals(1)
    }
}
