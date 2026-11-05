package com.local.videolib.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.local.videolib.ui.components.pillMenuTarget
import com.local.videolib.ui.components.pillMenuFrame
import org.junit.Assert.*
import org.junit.Test

class PillMenuMorphGeometryTest {
    @Test fun `top menu grows from the entire pill sharing its top and trailing edges`() {
        val target = pillMenuTarget(IntRect(260, 30, 396, 74), IntSize(420, 900), IntSize(230, 450), false, 8, 24, 24, LayoutDirection.Ltr)
        assertEquals(IntRect(166, 30, 396, 480), target)
    }
    @Test fun `bottom menu shares pill bottom edge and remains within safe area`() {
        val target = pillMenuTarget(IntRect(70, 790, 350, 854), IntSize(420, 900), IntSize(200, 200), true, 8, 24, 24, LayoutDirection.Ltr)
        assertEquals(IntRect(150, 654, 350, 854), target)
        val clipped = pillMenuTarget(IntRect(0, 0, 80, 44), IntSize(320, 360), IntSize(240, 300), false, 8, 24, 24, LayoutDirection.Ltr)
        assertTrue(clipped.left >= 8 && clipped.top >= 24 && clipped.bottom <= 336)
    }
    @Test fun `first and last animation frames match their exact source and destination`() {
        val source = Rect(200f, 30f, 336f, 74f)
        val target = Rect(100f, 30f, 336f, 330f)
        assertEquals(source, pillMenuFrame(source, target, 0f))
        assertEquals(target, pillMenuFrame(source, target, 1f))
        assertEquals(Rect(150f, 30f, 336f, 202f), pillMenuFrame(source, target, 0.5f))
    }
}
