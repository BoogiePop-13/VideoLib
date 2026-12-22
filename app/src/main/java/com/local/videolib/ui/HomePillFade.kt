package com.local.videolib.ui

import androidx.compose.animation.SplineBasedFloatDecayAnimationSpec
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Changing the pane or entering a modal mode disposes both the sampler and its animation. */
@Composable
internal fun rememberHomePillFade(state: ScrollableState?): HomePillFade? {
    if (state == null) return null
    val density = LocalDensity.current
    return key(state, density.density) {
        val scope = rememberCoroutineScope()
        remember { HomePillFade(scope, state, density) }
    }
}

private const val SampleNanos = 32_000_000L
private const val FlingHideDpPerSecond = 500f
private const val MinPredictedSpeedDpPerSecond = 340f

// Budget for the first speed sample, animation startup and a short fully hidden interval.
private val FadeHorizonNanos = HomePillFadeSpec.durationMillis * 1_000_000L + 4 * SampleNanos

/** The two pills share one opacity. Only a released, moving vertical fling may dim them. */
@Stable
internal class HomePillFade(
    private val scope: CoroutineScope,
    private val state: ScrollableState,
    density: Density,
) : NestedScrollConnection {
    private val decay = SplineBasedFloatDecayAnimationSpec(density)
    private val pixelsPerDp = density.density
    private val opacity = Animatable(1f)
    val alpha get() = opacity.value.coerceIn(0f, 1f)
    val placed by derivedStateOf { alpha > 0f }

    private var flingJob: Job? = null
    private var distanceDp = 0f
    private var hidden = false

    // Decide once at release, using the same spline as the lazy list/grid. A fast fling
    // can still hit the first or last row before the fade would finish.
    private fun canFinishFade(velocityY: Float): Boolean {
        val speed = abs(velocityY)
        if (speed < FlingHideDpPerSecond * pixelsPerDp) return false
        val tailSpeed = decay.getVelocityFromNanos(FadeHorizonNanos, 0f, speed)
        if (tailSpeed <= MinPredictedSpeedDpPerSecond * pixelsPerDp) return false

        val indicator = state.scrollIndicatorState ?: return false
        val offset = indicator.scrollOffset
        val size = indicator.contentSize
        val viewport = indicator.viewportSize
        if (offset == Int.MAX_VALUE || size == Int.MAX_VALUE || viewport == Int.MAX_VALUE) return false
        val remaining = if (velocityY < 0f) size - viewport - offset else offset
        return remaining >= decay.getValueFromNanos(FadeHorizonNanos, 0f, speed)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        interrupt()
        if (!canFinishFade(available.y)) return Velocity.Zero
        flingJob = scope.launch {
            // Check the initial motion once. A slow frame is not a signal that scrolling ended.
            val start = withFrameNanos { it }
            var elapsed: Long
            do {
                elapsed = withFrameNanos { it } - start
            } while (elapsed < SampleNanos)
            if (distanceDp * 1_000_000_000f / elapsed < FlingHideDpPerSecond) return@launch

            setHidden(true)
            // Cancellation can end scrolling without a nested post-fling callback.
            if (state.isScrollInProgress) {
                snapshotFlow { state.isScrollInProgress }.first { !it }
                setHidden(false)
            }
        }
        return Velocity.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput) {
            if (hidden || flingJob?.isActive == true) interrupt()
        } else if (!hidden && flingJob?.isActive == true) {
            distanceDp += abs(consumed.y) / pixelsPerDp
        }
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!hidden || !state.isScrollInProgress) interrupt()
        return Velocity.Zero
    }

    fun interrupt() {
        flingJob?.cancel()
        flingJob = null
        distanceDp = 0f
        setHidden(false)
    }

    private fun setHidden(value: Boolean) {
        if (hidden == value) return
        hidden = value
        scope.launch {
            opacity.animateTo(
                targetValue = if (value) 0f else 1f,
                animationSpec = HomePillFadeSpec,
                initialVelocity = 0f,
            )
        }
    }
}

/** Restore on first contact, even before a new drag crosses touch slop. Never consume input. */
internal fun Modifier.restoreHomePillsOnTouch(fade: HomePillFade?): Modifier {
    if (fade == null) return this
    return pointerInput(fade) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            fade.interrupt()
        }
    }
}

// Leave room for the 5/10 dp shadows in the composited layer without changing the layout.
private val PillShadowOutsets = LayerOutsets(24.dp)

internal fun Modifier.homePillFade(fade: HomePillFade?): Modifier {
    if (fade == null) return this
    return layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        layout(child.width, child.height) {
            // Unplaced children cannot intercept touches or expose invisible accessibility actions.
            if (fade.placed) child.placeWithLayer(0, 0) {
                alpha = fade.alpha
                outsets = PillShadowOutsets
            }
        }
    }
}
