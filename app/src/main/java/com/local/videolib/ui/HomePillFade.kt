package com.local.videolib.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Changing the pane or entering a modal mode disposes both the sampler and its animation. */
@Composable
internal fun rememberHomePillFade(state: ScrollableState?): HomePillFade? {
    if (state == null) return null
    val density = LocalDensity.current.density
    return key(state, density) {
        val scope = rememberCoroutineScope()
        remember { HomePillFade(scope, density) }
    }
}

private const val SampleNanos = 32_000_000L
private const val MinimumTravelDp = 12f
private const val DragHideDpPerSecond = 220f
private const val DragShowDpPerSecond = 105f
private const val FlingHideDpPerSecond = 500f
private const val FlingShowDpPerSecond = 340f

/** One frame clock for both pills. Only measure consumed vertical motion, never raw finger travel. */
@Stable
internal class HomePillFade(private val scope: CoroutineScope, private val density: Float) : NestedScrollConnection {
    private val opacity = Animatable(1f)
    val alpha get() = opacity.value.coerceIn(0f, 1f)
    val placed by derivedStateOf { alpha > 0.001f }

    private var sampling: Job? = null
    private var distanceDp = 0f
    private var coasting = false
    private var hidden = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val fling = source == NestedScrollSource.SideEffect
        // Only a user gesture may start a session. Its inertia may continue one.
        if (!fling || sampling?.isActive == true) recordMotion(consumed.y, fling)
        return Offset.Zero
    }

    fun recordMotion(deltaPx: Float, fling: Boolean = false) {
        if (deltaPx == 0f) return
        distanceDp += abs(deltaPx) / density
        coasting = fling
        if (sampling?.isActive == true) return
        sampling = scope.launch {
            var sampleStart = withFrameNanos { it }
            var travel = 0f
            while (true) {
                val now = withFrameNanos { it }
                val elapsed = now - sampleStart
                if (elapsed < SampleNanos) continue
                sampleStart = now
                val distance = distanceDp
                distanceDp = 0f
                if (distance == 0f) {
                    // This also covers a finger that stops without lifting and a fling hitting an edge.
                    setHidden(false)
                    break
                }
                val speed = distance * 1_000_000_000f / elapsed
                // Start restoring earlier during deceleration. Separate thresholds prevent flicker.
                val showSpeed = if (coasting) FlingShowDpPerSecond else DragShowDpPerSecond
                val hideSpeed = if (coasting) FlingHideDpPerSecond else DragHideDpPerSecond
                travel = if (speed <= showSpeed) 0f else travel + distance
                if (speed <= showSpeed) setHidden(false)
                else if (travel >= MinimumTravelDp && speed >= hideSpeed) setHidden(true)
            }
        }
    }

    private fun setHidden(value: Boolean) {
        if (hidden == value) return
        hidden = value
        scope.launch { opacity.animateTo(if (value) 0f else 1f, librarySpring()) }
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
