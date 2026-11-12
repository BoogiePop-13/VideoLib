package com.local.videolib.ui.components

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class GrayInteractionStateTest {
    @Test
    fun releaseClearsThePressedState() {
        val state = GrayInteractionState()
        val press = PressInteraction.Press(Offset.Zero)

        assertEquals(0.08f, state.update(press), 0.001f)
        assertEquals(0f, state.update(PressInteraction.Release(press)), 0.001f)
    }

    @Test
    fun cancellationClearsThePressedState() {
        val state = GrayInteractionState()
        val press = PressInteraction.Press(Offset.Zero)
        state.update(press)

        assertEquals(0f, state.update(PressInteraction.Cancel(press)), 0.001f)
    }

    @Test
    fun cancellingOnePressKeepsTheOtherPressVisible() {
        val state = GrayInteractionState()
        val first = PressInteraction.Press(Offset.Zero)
        val second = PressInteraction.Press(Offset.Zero)
        state.update(first)
        state.update(second)

        assertEquals(0.08f, state.update(PressInteraction.Cancel(first)), 0.001f)
        assertEquals(0f, state.update(PressInteraction.Release(second)), 0.001f)
    }

    @Test
    fun releaseRestoresTheKeyboardFocusState() {
        val state = GrayInteractionState()
        val focus = FocusInteraction.Focus()
        val press = PressInteraction.Press(Offset.Zero)

        assertEquals(0.04f, state.update(focus), 0.001f)
        assertEquals(0.08f, state.update(press), 0.001f)
        assertEquals(0.04f, state.update(PressInteraction.Release(press)), 0.001f)
        assertEquals(0f, state.update(FocusInteraction.Unfocus(focus)), 0.001f)
    }

    @Test
    fun releaseRestoresThePointerHoverState() {
        val state = GrayInteractionState()
        val hover = HoverInteraction.Enter()
        val press = PressInteraction.Press(Offset.Zero)

        assertEquals(0.04f, state.update(hover), 0.001f)
        state.update(press)
        assertEquals(0.04f, state.update(PressInteraction.Cancel(press)), 0.001f)
        assertEquals(0f, state.update(HoverInteraction.Exit(hover)), 0.001f)
    }

    @Test
    fun anUnrelatedReleaseDoesNotClearAnActivePress() {
        val state = GrayInteractionState()
        val active = PressInteraction.Press(Offset.Zero)
        val unrelated = PressInteraction.Press(Offset.Zero)
        state.update(active)

        assertEquals(0.08f, state.update(PressInteraction.Release(unrelated)), 0.001f)
        assertEquals(0f, state.update(PressInteraction.Release(active)), 0.001f)
    }

    @Test
    fun rapidPressAndReleaseCyclesLeaveNoGrayOverlay() {
        val state = GrayInteractionState()
        repeat(120) {
            val press = PressInteraction.Press(Offset.Zero)
            assertEquals(0.08f, state.update(press), 0.001f)
            assertEquals(0f, state.update(PressInteraction.Release(press)), 0.001f)
        }
    }
}
