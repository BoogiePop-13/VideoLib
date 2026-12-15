package com.local.videolib.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class GlassAccentTest {
    private fun contrast(text: Color, content: Color): Float {
        val glass = LibraryPillBackgroundColor.compositeOver(content)
        val selected = LibraryPillSelectionColor.compositeOver(glass)
        return (selected.luminance() + .05f) / (text.luminance() + .05f)
    }

    @Test fun retainsOriginalTextIfAlreadyLegibleAndUsesDarkCompanionForLightBlue() {
        val light = Color(0xFF85BDFF)
        val dark = Color(0xFF002F63)
        assertEquals(dark, readableGlassAccent(light, dark))
        assertEquals(dark, readableGlassAccent(dark, Color.White))
        assertEquals(light, headerAccent(light, dark, 0f))
        assertEquals(dark, headerAccent(light, dark, 1f))
    }

    @Test fun dynamicAndFixedTextIsLegibleOverTheLightestAndDarkestCovers() {
        for (primary in listOf(Color(0xFF0068D0), Color(0xFFFEC9FF), Color(0xFF8BFCD6), Color(0xFF865BE7))) {
            val fg = readableGlassAccent(primary, Color.White)
            assertTrue(contrast(fg, Color.Black) >= 4.5f)
            assertTrue(contrast(fg, Color.White) >= 4.5f)
            assertTrue(fg.alpha == 1f)
        }
    }
}
