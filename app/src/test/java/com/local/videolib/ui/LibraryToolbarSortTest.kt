package com.local.videolib.ui

import android.graphics.RenderNode
import android.view.Gravity
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.SortOption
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryToolbarSortTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var library: LibraryViewModel

    @Before fun render() {
        compose.runOnUiThread {
            library = ViewModelProvider(compose.activity)[LibraryViewModel::class.java]
            library.updateSort(SortOption.SIZE_DESC)
        }
        compose.setContent {
            VideoLibTheme {
                val haze = rememberHazeState()
                PillMenuOverlayHost {
                    Box(Modifier.fillMaxSize().hazeSource(haze))
                    Box(Modifier.align(Alignment.TopEnd)) {
                        LibraryToolbar(library, {}, {}, 0, {}, false, {}, {}, haze) { 1f }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun openSort(): AlertDialog {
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
}
