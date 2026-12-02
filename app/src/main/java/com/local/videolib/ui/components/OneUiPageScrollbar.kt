package com.local.videolib.ui.components

import android.content.res.Configuration
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.theme.VideoLibTheme
import kotlinx.coroutines.delay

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

/** Reads rapidly changing lazy-list metrics in the draw pass, keeping media rows out of recomposition. */
@Composable
internal fun OneUiPageScrollbar(
    state: ScrollableState?,
    headerHeight: IntState,
    modifier: Modifier = Modifier,
) {
    if (state == null) return
    var visible by remember(state) { mutableStateOf(true) }
    LaunchedEffect(state, state.isScrollInProgress) {
        visible = true
        if (!state.isScrollInProgress) {
            delay(700)
            visible = false
        }
    }
    val opacity = animateFloatAsState(if (visible) 1f else 0f,
        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow), label = "pageScrollbar")
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val leftInset = WindowInsets.safeDrawing.getLeft(density, direction)
    val rightInset = WindowInsets.safeDrawing.getRight(density, direction)
    val bottomInset = WindowInsets.navigationBars.getBottom(density)
    Canvas(modifier.fillMaxSize()) {
        val indicator = state.scrollIndicatorState ?: return@Canvas
        val top = headerHeight.intValue.toFloat().coerceIn(0f, size.height)
        val trackSize = size.height - top - bottomInset - 12.dp.toPx()
        val thumb = calculateScrollbarThumb(indicator.scrollOffset, indicator.contentSize, indicator.viewportSize,
            trackSize, 48.dp.toPx()) ?: return@Canvas
        val width = 3.dp.toPx()
        val x = if (direction == LayoutDirection.Rtl) leftInset + 2.dp.toPx()
            else size.width - rightInset - 2.dp.toPx() - width
        drawRoundRect(accent.copy(alpha = opacity.value.coerceIn(0f, 1f)),
            topLeft = Offset(x, top + thumb.offset), size = Size(width, thumb.length),
            cornerRadius = CornerRadius(width / 2f))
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
