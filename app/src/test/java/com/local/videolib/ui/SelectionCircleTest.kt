package com.local.videolib.ui

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.OneUiHeaderTestActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port-xxxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SelectionCircleTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private lateinit var host: View
    private var editing by mutableStateOf(false)
    private var checked by mutableStateOf(true)

    private fun showCircle(accent: Color) {
        compose.setContent {
            host = LocalView.current
            MaterialTheme(colorScheme = lightColorScheme(primary = accent, onPrimary = Color.White)) {
                Box(Modifier.size(22.dp).testTag("check")) {
                    if (editing) SelectionCircle(checked)
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { editing = true }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(32)
    }

    @Test fun firstLongPressDrawsTheShortLegBeforeTheRisingStrokeAndCanReverse() {
        showCircle(Color(0xFF1265CE))
        assertFalse(frame().hasInk(5f, 13f))
        compose.mainClock.advanceTimeBy(96)
        val partial = frame()
        assertTrue(partial.hasInk(5f, 13f))
        assertTrue(partial.hasInk(9f, 17f))
        assertFalse(partial.hasInk(19f, 7f))
        compose.mainClock.advanceTimeBy(600)
        assertTrue(frame().hasInk(19f, 7f))
        compose.runOnIdle { checked = false }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(96)
        val retreating = frame()
        assertTrue(retreating.hasInk(5f, 13f))
        assertFalse("tip ${retreating.sample(19f, 7f)}", retreating.hasInk(19f, 7f))
        compose.runOnIdle { checked = true }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        assertTrue(frame().hasInk(19f, 7f))
    }

    @Test fun lightAccentsKeepADarkGrayCheckAndTheOriginalFill() {
        val accent = Color(0xFF9CD7F5)
        showCircle(accent)
        compose.mainClock.advanceTimeBy(600)
        val result = frame()
        assertTrue(result.hasInk(14f, 12f))
        assertTrue(result.sample(14f, 12f).luminance() < 0.15f)
        assertTrue(abs(result.sample(12f, 4f).luminance() - accent.luminance()) < 0.02f)
    }

    private fun frame(): PixelMap {
        val bounds = compose.onNodeWithTag("check").fetchSemanticsNode().boundsInRoot
        return compose.runOnIdle { host.renderPixels(bounds) }
    }

    // Original 24-unit check path in a 14 dp icon centered inside a 22 dp circle.
    private fun PixelMap.sample(x: Float, y: Float): Color {
        fun coordinate(v: Float) = ((4f + 14f * v / 24f) * width / 22f - 0.5f).roundToInt()
        return this[coordinate(x), coordinate(y)]
    }

    private fun PixelMap.hasInk(x: Float, y: Float): Boolean {
        val color = sample(x, y)
        return color.alpha > 0.9f && color.red in 0.01f..0.96f &&
            abs(color.red - color.green) < 0.04f && abs(color.red - color.blue) < 0.04f
    }
}
