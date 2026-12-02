package com.local.videolib.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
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
        assertEquals(expected, textColor("按名称"))
    }

    private fun assertMonetColors() {
        val expected = Color(compose.activity.getColor(R.color.settings_accent))
        assertEquals(expected, primary)
        assertEquals(Color(compose.activity.getColor(R.color.settings_on_accent)), onPrimary)
        assertEquals(expected, textColor("按名称"))
    }

    private fun textColor(text: String): Color {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single().layoutInput.style.color
    }
}
