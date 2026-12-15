package com.local.videolib.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.local.videolib.R
import com.local.videolib.ui.theme.VideoLibTheme
import org.junit.Assert.assertEquals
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
class LibraryAccentTest {
    @get:Rule val compose = createAndroidComposeRule<OneUiHeaderTestActivity>()
    private var primary = Color.Unspecified
    private var onPrimary = Color.Unspecified
    private var forcedDark by mutableStateOf<Boolean?>(null)

    @Before fun composeMenuItems() {
        compose.setContent {
            VideoLibTheme(darkTheme = forcedDark ?: isSystemInDarkTheme()) {
                val colors = MaterialTheme.colorScheme
                SideEffect { primary = colors.primary; onPrimary = colors.onPrimary }
                Column {
                    LibraryDropdownMenuItem("按名称", selected = true, pillStyle = true, onClick = {})
                    LibraryDropdownMenuItem("自定义操作", selected = true, pillStyle = true,
                        contentColor = Color.Red, onClick = {})
                }
            }
        }
    }

    @Test fun selectedMenuAndThemeShareTheSettingsMonetPalette() {
        assertMonetColors()
    }

    @Test @Config(qualifiers = "w412dp-h892dp-port-night")
    fun darkSelectedMenuAndThemeShareTheSettingsMonetPalette() {
        assertMonetColors()
    }

    @Test fun explicitActionColorsKeepTheirMeaning() {
        assertEquals(Color.Red, textColor("自定义操作"))
    }

    @Test fun explicitThemeModeUsesTheMatchingSystemPalette() {
        compose.runOnIdle { forcedDark = true }
        compose.waitForIdle()
        val expected = Color(compose.activity.getColor(android.R.color.system_accent1_200))
        assertEquals(expected, primary)
        assertEquals(Color(compose.activity.getColor(android.R.color.system_accent1_800)), onPrimary)
        assertReadablePaletteText()
    }

    private fun assertMonetColors() {
        val expected = Color(compose.activity.getColor(R.color.settings_accent))
        assertEquals(expected, primary)
        assertEquals(Color(compose.activity.getColor(R.color.settings_on_accent)), onPrimary)
        assertReadablePaletteText()
    }

    private fun assertReadablePaletteText() {
        val text = textColor("按名称")
        val background = LibraryPillSelectionColor.compositeOver(LibraryPillBackgroundColor.compositeOver(Color.Black))
        fun contrast(color: Color) = (background.luminance() + 0.05f) / (color.luminance() + 0.05f)
        assertTrue("The selected item must remain readable on light glass", contrast(text) >= 4.5f)
        when {
            contrast(primary) >= 4.5f -> assertEquals(primary, text)
            contrast(onPrimary) >= 4.5f -> assertEquals(onPrimary, text)
            else -> {
                // The fallback may only reduce brightness, retaining the palette's RGB proportions.
                val scale = maxOf(text.red, text.green, text.blue) / maxOf(primary.red, primary.green, primary.blue)
                assertTrue(scale in 0.01f..1f)
                assertEquals(primary.red * scale, text.red, 0.008f)
                assertEquals(primary.green * scale, text.green, 0.008f)
                assertEquals(primary.blue * scale, text.blue, 0.008f)
            }
        }
    }

    private fun textColor(text: String): Color {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single().layoutInput.style.color
    }
}
