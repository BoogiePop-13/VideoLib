package com.local.videolib.ui.settings

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.local.videolib.R
import dev.oneuiproject.oneui.design.R as OneUiR
import dev.oneuiproject.oneui.layout.ToolbarLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class SettingsInitialRenderingTest {
    @get:Rule val compose = createAndroidComposeRule<BackgroundPlaybackSettingsActivity>()
    private lateinit var root: ToolbarLayout
    private lateinit var list: RecyclerView

    @Before fun openBackgroundPlaybackSettings() {
        compose.waitForIdle()
        compose.runOnIdle {
            root = compose.activity.findViewById(R.id.settings_toolbar)
            val fragment = compose.activity.supportFragmentManager
                .findFragmentById(R.id.settings_container) as OneUiBackgroundPlaybackFragment
            list = fragment.listView
        }
    }

    @Test fun initialFrameShowsTheEntireLastCardWithoutScrolling() {
        compose.runOnIdle { assertLastCardAndEmptySpaceAreVisible() }
    }

    @Test @Config(qualifiers = "w412dp-h892dp-port-night")
    fun darkInitialFrameShowsTheEntireLastCardWithoutScrolling() {
        compose.runOnIdle { assertLastCardAndEmptySpaceAreVisible() }
    }

    @Test fun headerExpansionAndCollapseKeepTheLastCardVisible() {
        for (expanded in listOf(true, false)) {
            compose.runOnIdle { root.setExpanded(expanded, false) }
            compose.waitForIdle()
            compose.runOnIdle { assertLastCardAndEmptySpaceAreVisible() }
        }
    }

    @Test fun preferencesProvideTheBackPillWithAFullWindowHazeSource() {
        compose.runOnIdle {
            val source = requireNotNull(compose.activity.supportFragmentManager
                .findFragmentById(R.id.settings_container)).requireView()
            val frame = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            try {
                source.draw(Canvas(frame))
            } finally {
                frame.recycle()
            }
            val area = compose.activity.hazeState.areas.single()
            assertEquals(list.width.toFloat(), area.size.width, 1f)
            assertEquals(list.height.toFloat(), area.size.height, 1f)
            assertNotNull("Native rows must be recorded for live background blur", area.contentLayer)
        }
    }

    @Test fun nativeListStillExpandsTheHeaderThroughTheGlassSource() {
        val collapsedTop = compose.runOnIdle { root.appBarLayout.top }
        compose.runOnIdle {
            val coordinator = root.findViewById<CoordinatorLayout>(OneUiR.id.toolbarlayout_coordinator_layout)
            val distance = (180 * list.resources.displayMetrics.density).toInt()
            assertTrue(list.startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH))
            assertEquals(ViewCompat.SCROLL_AXIS_VERTICAL, coordinator.nestedScrollAxes)
            // Reversing a gesture at the beginning should still unfold the already compact bar.
            list.dispatchNestedPreScroll(0, 8, IntArray(2), null, ViewCompat.TYPE_TOUCH)
            list.dispatchNestedScroll(0, 0, 0, -distance, null, ViewCompat.TYPE_TOUCH)
            list.stopNestedScroll(ViewCompat.TYPE_TOUCH)
            assertEquals(0, coordinator.nestedScrollAxes)
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(root.appBarLayout.top > collapsedTop)
            assertLastCardAndEmptySpaceAreVisible()
        }
    }

    private fun assertLastCardAndEmptySpaceAreVisible() {
        val lastPosition = requireNotNull(list.adapter).itemCount - 1
        val row = list.findViewHolderForAdapterPosition(lastPosition)?.itemView
        assertNotNull("All background playback options must be attached on entry", row)
        requireNotNull(row)
        assertFalse("This regression concerns a short list with empty space below", list.canScrollVertically(1))
        val density = list.resources.displayMetrics.density
        val bitmap = Bitmap.createBitmap(list.width, list.height, Bitmap.Config.ARGB_8888)
        try {
            list.draw(Canvas(bitmap))
            val x = row.left + row.width / 2
            val y = row.bottom - (6 * density).toInt()
            assertEquals("The last card must remain painted after the header positions its rows",
                list.context.getColor(R.color.settings_card_surface), bitmap.getPixel(x, y))
            assertEquals("Native final-row corners must still close the card",
                list.context.getColor(R.color.settings_canvas), bitmap.getPixel(row.left + 1, row.bottom - 1))
            val belowCard = row.bottom + (24 * density).toInt()
            assertEquals("Space below the card must use the page canvas",
                list.context.getColor(R.color.settings_canvas), bitmap.getPixel(x, belowCard))
        } finally {
            bitmap.recycle()
        }
    }
}
