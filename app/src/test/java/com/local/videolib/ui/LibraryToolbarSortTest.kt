package com.local.videolib.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RenderNode
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelProvider
import com.local.videolib.R
import com.local.videolib.data.LibraryProjectionBuilder
import com.local.videolib.data.LibraryProjectionInput
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.SortOption
import com.local.videolib.data.VideoItem
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import com.local.videolib.ui.components.PillMenuOverlayHost
import com.local.videolib.ui.theme.VideoLibTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryToolbarSortTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var library: LibraryViewModel
    private lateinit var host: View
    private val overlap = mutableFloatStateOf(1f)
    private val fontScale = mutableFloatStateOf(1f)
    private val detailPage = mutableStateOf<Boolean?>(null)
    private val useHazeSource = mutableStateOf(true)
    private val backdrop = Color(0xFF385879)

    @Before fun render() {
        compose.runOnUiThread {
            library = ViewModelProvider(compose.activity)[LibraryViewModel::class.java]
            library.updateSort(SortOption.SIZE_DESC)
        }
        compose.setContent {
            host = LocalView.current
            val density = Density(LocalDensity.current.density, fontScale.floatValue)
            CompositionLocalProvider(LocalDensity provides density) {
                VideoLibTheme {
                    val haze = rememberHazeState()
                    PillMenuOverlayHost {
                        Box(Modifier.fillMaxSize().background(backdrop))
                        if (useHazeSource.value) Box(Modifier.fillMaxSize().hazeSource(haze))
                        Box(Modifier.align(Alignment.TopEnd).testTag("tools")) {
                            LibraryToolbar(library, {}, {}, 0, {}, false, {}, {}, haze,
                                inFolder = detailPage.value ?: (library.currentFolder != null),
                                headerOverlap = { overlap.floatValue },
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun folderPillRevealsOnlyOnOverlapAndLeavesTheActionsAtTheTop() {
        compose.runOnIdle {
            // Native CPU rendering can sample the tint, but has no RenderScript input surface.
            useHazeSource.value = false
            val video = VideoItem(1L, "content://media/external_primary/video/media/1", "sample.mp4",
                6000L, 2048L, 7L, "Camera", 100L, "DCIM/Camera/")
            library.applyProjection(LibraryProjectionBuilder().build(LibraryProjectionInput(listOf(video))))
            library.openFolder(library.filteredFolders.single())
            assertNotNull(library.currentFolder)
        }
        fun backgroundAt(fraction: Float): Color {
            compose.runOnIdle { overlap.floatValue = fraction }
            compose.waitForIdle()
            val bounds = compose.onNodeWithTag("tools").fetchSemanticsNode().boundsInRoot
            val frame = compose.runOnIdle { host.renderPixels(bounds) }
            // Above the center icon, inside the straight section of the glass surface.
            return frame[frame.width / 2, frame.height / 8]
        }
        assertEquals(backdrop, backgroundAt(0f))
        val partial = backgroundAt(0.5f)
        val full = backgroundAt(1f)
        assertTrue(partial.red > backdrop.red && partial.red < full.red)
        assertEquals(backdrop, backgroundAt(0f))
        for (icon in listOf("切换视图", "搜索", "更多")) {
            compose.onNodeWithContentDescription(icon).assertIsDisplayed().assertIsEnabled()
        }
    }

    @Test fun homeAndFolderPagesUseTheSameOpaqueToolIcons() {
        compose.runOnIdle {
            useHazeSource.value = false
            overlap.floatValue = 0f
        }
        val icons = listOf("切换视图", "搜索", "更多")
        val bounds = icons.map { compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }
        fun contrastOnPage(inFolder: Boolean): List<Float> {
            compose.runOnIdle { detailPage.value = inFolder }
            return compose.runOnIdle {
                bounds.map { area ->
                    val pixels = host.renderPixels(area)
                    var contrast = 0f
                    for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
                        val pixel = pixels[x, y]
                        contrast += abs(pixel.red - backdrop.red) + abs(pixel.green - backdrop.green) +
                            abs(pixel.blue - backdrop.blue)
                    }
                    contrast
                }
            }
        }
        val start = contrastOnPage(inFolder = false)
        for (inFolder in listOf(true, false)) {
            val actual = contrastOnPage(inFolder)
            icons.forEachIndexed { index, icon ->
                assertTrue("$icon must be painted", start[index] > 0f)
                assertEquals("$icon on detail page = $inFolder", 1f, actual[index] / start[index], 0.035f)
            }
        }
    }

    private fun openMoreMenu() {
        compose.onNodeWithContentDescription("更多").performClick()
        compose.waitForIdle()
        // The morph enables input only after the first host draw has prepared its layer.
        compose.runOnIdle {
            val root = compose.activity.window.decorView
            val frame = RenderNode("toolbar-test")
            frame.setPosition(0, 0, root.width, root.height)
            root.draw(frame.beginRecording())
            frame.endRecording()
            frame.discardDisplayList()
        }
        compose.mainClock.advanceTimeBy(400)
    }

    @Test fun hiddenItemsActionFitsOnOneLineAt115PercentFontScale() {
        val originallyShowing = compose.runOnIdle {
            val showing = library.showHidden
            if (!showing) library.toggleShowHidden()
            fontScale.floatValue = 1.15f
            showing
        }
        try {
            openMoreMenu()
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText("不显示隐藏项", useUnmergedTree = true).assertIsDisplayed()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val label = layouts.single()
            assertEquals(1, label.lineCount)
            val textLength = label.layoutInput.text.length
            assertEquals(textLength, label.getLineEnd(0, visibleEnd = true))
            assertTrue(label.getBoundingBox(textLength - 1).right <= label.size.width + 1f)
        } finally {
            if (!originallyShowing) compose.runOnIdle { library.toggleShowHidden() }
        }
    }

    private fun openSort(): AlertDialog {
        openMoreMenu()
        compose.onNodeWithText("排序").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("大小").assertDoesNotExist()
        compose.onNodeWithText("最近修改").assertDoesNotExist()
        compose.onNodeWithText("设置").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("排序").performClick()
        compose.mainClock.advanceTimeBy(48)
        compose.runOnIdle { assertTrue("Sort dialog should open during the reverse morph", ShadowDialog.getLatestDialog()?.isShowing == true) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("排序").assertDoesNotExist()
        return compose.runOnIdle {
            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            assertTrue(dialog.isShowing)
            val window = requireNotNull(dialog.window)
            assertEquals(Gravity.BOTTOM, window.attributes.gravity and Gravity.VERTICAL_GRAVITY_MASK)
            assertTrue(window.attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0)
            assertEquals(compose.activity.getString(android.R.string.cancel), dialog.getButton(AlertDialog.BUTTON_NEGATIVE).text.toString())
            val list = dialog.listView!!
            assertEquals(listOf("最近修改", "名称", "大小", "时长"),
                (0 until list.count).map { list.adapter.getItem(it).toString() })
            assertEquals(2, list.checkedItemPosition)
            dialog
        }
    }

    @Test fun choosingAnOptionChangesTheLibraryAndTheSettingsPreference() {
        val dialog = openSort()
        compose.runOnIdle {
            val list = dialog.listView!!
            list.performItemClick(list.adapter.getView(1, null, list), 1, list.adapter.getItemId(1))
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertFalse(dialog.isShowing)
            assertEquals(SortOption.NAME_ASC, library.sort)
            assertEquals("NAME_ASC", PrefsStore(compose.activity).sortName)
        }
        compose.onNodeWithContentDescription("更多").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w412dp-h892dp-port-night")
    fun cancellingLeavesTheOrderUnchangedAndClosesBothOverlays() {
        val dialog = openSort()
        compose.runOnIdle { dialog.cancel() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("更多").assertIsDisplayed()
        compose.runOnIdle { assertEquals(SortOption.SIZE_DESC, library.sort) }
    }

    @Test fun folderGroupingIsBelowTheSortChoicesAndAppliesOnlyOnDone() {
        compose.runOnIdle { detailPage.value = true }
        val first = openSort()
        compose.runOnIdle {
            val toggle = requireNotNull(first.findViewById<SwitchCompat>(R.id.sort_group_by_date))
            val options = requireNotNull(first.listView)
            val listPosition = IntArray(2)
            val togglePosition = IntArray(2)
            options.getLocationInWindow(listPosition)
            toggle.getLocationInWindow(togglePosition)
            assertTrue(options.height > 0)
            assertTrue(togglePosition[1] >= listPosition[1] + options.height)
            val divider = requireNotNull(first.findViewById<View>(R.id.sort_group_divider))
            val rendered = Bitmap.createBitmap(divider.width, divider.height, Bitmap.Config.ARGB_8888)
            divider.draw(Canvas(rendered))
            var dashCount = 0
            var insideDash = false
            for (x in 0 until rendered.width) {
                val hasInk = (0 until rendered.height).any { y ->
                    android.graphics.Color.alpha(rendered.getPixel(x, y)) > 48
                }
                if (hasInk && !insideDash) dashCount++
                insideDash = hasInk
            }
            assertTrue("Expected visible, separated dots above the date switch", dashCount >= 10)
            assertFalse(toggle.isChecked)
            toggle.performClick()
            assertFalse(library.groupFolderVideosByDate)
            first.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        }
        compose.waitForIdle()

        val second = openSort()
        compose.runOnIdle {
            val toggle = requireNotNull(second.findViewById<SwitchCompat>(R.id.sort_group_by_date))
            assertFalse(toggle.isChecked)
            toggle.performClick()
            second.getButton(AlertDialog.BUTTON_POSITIVE).apply {
                assertEquals("完成", text.toString())
                performClick()
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(library.groupFolderVideosByDate)
            assertTrue(PrefsStore(compose.activity).groupFolderVideosByDate)
            assertEquals(SortOption.SIZE_DESC, library.sort)
        }
    }
}
