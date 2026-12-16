package com.local.videolib.ui.components

import android.content.res.Configuration
import android.view.ViewConfiguration
import androidx.appcompat.view.ContextThemeWrapper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.use
import com.local.videolib.R
import com.local.videolib.ui.settings.SettingsGlassGeometry
import com.local.videolib.ui.theme.VideoLibTheme
import com.local.videolib.ui.theme.oneUiSettingsTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlin.math.roundToInt

internal data class ScrollbarThumb(val offset: Float, val length: Float)

/** ScrollIndicatorState uses Int.MAX_VALUE while a lazy layout has not been measured. */
internal fun calculateScrollbarThumb(
    scrollOffset: Int,
    contentSize: Int,
    viewportSize: Int,
    trackSize: Float,
    minimumLength: Float,
): ScrollbarThumb? {
    if (scrollOffset == Int.MAX_VALUE || contentSize == Int.MAX_VALUE || viewportSize == Int.MAX_VALUE ||
        viewportSize <= 0 || contentSize <= viewportSize || trackSize <= 0f) return null
    val length = (trackSize * viewportSize.toFloat() / contentSize)
        .coerceIn(minimumLength.coerceIn(0f, trackSize), trackSize)
    val progress = scrollOffset.coerceIn(0, contentSize - viewportSize).toFloat() / (contentSize - viewportSize)
    return ScrollbarThumb((trackSize - length) * progress, length)
}

internal fun scrollbarDragFraction(thumbOffset: Float, trackTravel: Float, delta: Float): Float =
    if (trackTravel > 0f) ((thumbOffset + delta) / trackTravel).coerceIn(0f, 1f) else 0f

/** The settings theme supplies both the visible thumb and its padded touch width. */
@Composable
internal fun OneUiPageScrollbar(
    state: ScrollableState?,
    headerHeight: IntState,
    modifier: Modifier = Modifier,
    onDrag: () -> Unit = {},
) {
    if (state == null) return
    val context = LocalContext.current
    val theme = context.oneUiSettingsTheme()
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val drawable = remember(context, theme, accent) {
        ContextThemeWrapper(context, theme)
            .obtainStyledAttributes(intArrayOf(android.R.attr.scrollbarThumbVertical)).use {
                it.getDrawable(0)?.mutate()?.apply { setTint(accent) }
            }
    } ?: return

    val requests = remember(state) { Channel<Float?>(Channel.CONFLATED) }
    LaunchedEffect(state) {
        requests.receiveAsFlow().collectLatest { fraction ->
            if (fraction == null) state.stopScroll(MutatePriority.UserInput) else state.seekScrollbar(fraction)
        }
    }

    var dragFraction by remember(state) { mutableStateOf<Float?>(null) }
    val dragging = dragFraction != null
    var visible by remember(state) { mutableStateOf(false) }
    // A restored index or a programmatic jump is not a user drag. Observe the actual
    // gesture, including short swipes that start and end between two compositions.
    LaunchedEffect(state) {
        val source = when (state) {
            is LazyListState -> state.interactionSource
            is LazyGridState -> state.interactionSource
            else -> return@LaunchedEffect
        }
        source.interactions.collect { if (it is DragInteraction.Start) visible = true }
    }
    val scrolling = state.isScrollInProgress
    LaunchedEffect(state, visible, scrolling, dragging) {
        if (dragging) {
            visible = true
        } else if (visible && !scrolling) {
            delay(ViewConfiguration.getScrollDefaultDelay().toLong())
            visible = false
        }
    }
    // Do not carry an outgoing pane's fade or hit target into the next pane.
    val opacity = key(state) {
        animateFloatAsState(
            if (visible) 1f else 0f,
            tween(ViewConfiguration.getScrollBarFadeDuration()),
            label = "pageScrollbar",
        )
    }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val edgeInset = if (direction == LayoutDirection.Rtl) WindowInsets.safeDrawing.getLeft(density, direction)
        else WindowInsets.safeDrawing.getRight(density, direction)
    val bottomInset = WindowInsets.navigationBars.getBottom(density)
    val bottomFeather = with(density) { dimensionResource(R.dimen.settings_edge_fog_feather).roundToPx() }
    val bottomSpacing = with(density) { dimensionResource(R.dimen.settings_content_bottom_spacing).roundToPx() }
    val bottom = SettingsGlassGeometry.edgeExtent(bottomInset, bottomFeather) + bottomSpacing
    val width = drawable.intrinsicWidth.takeIf { it > 0 }
        ?: ViewConfiguration.get(context).scaledScrollBarSize
    var height by remember { mutableIntStateOf(0) }
    val top = headerHeight.intValue.coerceIn(0, height)
    val trackHeight = (height - top - bottom).toFloat()
    val thumb = state.scrollIndicatorState?.let {
        calculateScrollbarThumb(0, it.contentSize, it.viewportSize, trackHeight, width * 2f)
    }
    val travel = if (thumb != null) trackHeight - thumb.length else 0f
    val currentTravel by rememberUpdatedState(travel)
    val onMovement by rememberUpdatedState(onDrag)

    Box(modifier.fillMaxSize().onSizeChanged { height = it.height }) {
        if (thumb != null && (visible || opacity.value > 0.01f)) {
            Canvas(
                Modifier.align(Alignment.TopEnd)
                    .offset {
                        val position = dragFraction?.let { it * travel } ?: state.scrollbarOffset(travel)
                        IntOffset(-edgeInset, top + position.roundToInt())
                    }
                    .width(with(density) { width.toDp() })
                    .height(with(density) { thumb.length.toDp() })
                    .pointerInput(state) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val initialTravel = currentTravel
                            if (initialTravel <= 0f || opacity.value <= 0.01f) return@awaitEachGesture
                            down.consume()
                            val initialOffset = state.scrollbarOffset(initialTravel)
                            var distance = 0f
                            var moved = false
                            dragFraction = scrollbarDragFraction(initialOffset, initialTravel, 0f)
                            requests.trySend(null)
                            try {
                                while (true) {
                                    val change = awaitPointerEvent().changes.find { it.id == down.id } ?: break
                                    if (change.isConsumed) break
                                    val delta = change.positionChange().y
                                    if (delta != 0f) {
                                        if (!moved) {
                                            moved = true
                                            onMovement()
                                        }
                                        distance += delta
                                        val fraction = scrollbarDragFraction(initialOffset, initialTravel, distance)
                                        dragFraction = fraction
                                        requests.trySend(fraction)
                                    }
                                    change.consume()
                                    if (!change.pressed) break
                                }
                            } finally {
                                dragFraction = null
                            }
                        }
                    },
            ) {
                drawable.alpha = (opacity.value.coerceIn(0f, 1f) * 255f).roundToInt()
                drawable.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
                drawIntoCanvas { drawable.draw(it.nativeCanvas) }
            }
        }
    }
}

private fun ScrollableState.scrollbarOffset(travel: Float): Float {
    if (!canScrollBackward) return 0f
    if (!canScrollForward) return travel
    val indicator = scrollIndicatorState ?: return 0f
    val offset = indicator.scrollOffset
    if (offset == Int.MAX_VALUE) return 0f
    return travel * scrollbarDragFraction(offset.toFloat(), (indicator.contentSize - indicator.viewportSize).toFloat(), 0f)
}

private suspend fun ScrollableState.seekScrollbar(fraction: Float) {
    val indicator = scrollIndicatorState ?: return
    val range = indicator.contentSize - indicator.viewportSize
    if (indicator.contentSize == Int.MAX_VALUE || indicator.viewportSize == Int.MAX_VALUE ||
        indicator.scrollOffset == Int.MAX_VALUE || range <= 0) return
    if (fraction == 0f || fraction == 1f) {
        when (this) {
            is LazyListState -> requestScrollToItem(
                if (fraction == 0f) 0 else (layoutInfo.totalItemsCount - 1).coerceAtLeast(0),
            )
            is LazyGridState -> requestScrollToItem(
                if (fraction == 0f) 0 else (layoutInfo.totalItemsCount - 1).coerceAtLeast(0),
            )
        }
        return
    }
    scroll(MutatePriority.UserInput) {
        scrollBy(range * fraction - indicator.scrollOffset)
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 412, heightDp = 892)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 412, heightDp = 892)
@Composable
private fun OneUiPageScrollbarPreview() {
    VideoLibTheme {
        val list = rememberLazyListState(initialFirstVisibleItemIndex = 10)
        val header = remember { mutableIntStateOf(0) }
        Box(Modifier.fillMaxSize()) {
            LazyColumn(state = list) { items(100) { Text("视频 $it", style = MaterialTheme.typography.headlineLarge) } }
            OneUiPageScrollbar(list, header)
        }
    }
}
