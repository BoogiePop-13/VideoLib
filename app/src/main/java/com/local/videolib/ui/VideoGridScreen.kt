package com.local.videolib.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import com.local.videolib.ui.components.animateGrayColor
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.local.videolib.R
import androidx.compose.ui.unit.dp
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository

/** 按实际列宽算缩略图目标像素：屏幕宽 - 左右 16dp - 列间距 8dp，除以列数 */
@Composable
internal fun gridThumbPx(columns: Int, horizontalPaddingDp: Int = 16, gapDp: Int = 8): Int {
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val cellDp = (screenWidthDp - horizontalPaddingDp * 2 - gapDp * (columns - 1)).coerceAtLeast(1) / columns
    return with(density) { cellDp.dp.roundToPx() }
}

@Composable
fun VideoGrid(
    items: List<VideoItem>,
    repository: VideoRepository,
    selection: Set<String>,
    selectionMode: Boolean,
    resumePositions: Map<String, Long> = emptyMap(),
    header: (@Composable () -> Unit)? = null,
    columns: Int = 3,
    state: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    onClick: (VideoItem) -> Unit,
    onLongClick: (VideoItem) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = 16.dp,
            top = topPadding,
            end = 16.dp,
            bottom = 8.dp + bottomPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (header != null) {
            item(span = { GridItemSpan(maxLineSpan) }) { header() }
        }
        items(items, key = { it.uriString }) { item ->
            VideoCell(
                item = item,
                repository = repository,
                selected = selection.contains(item.uriString),
                selectionMode = selectionMode,
                aspect = if (columns == 2) 16f / 9f else 1f,
                thumbSize = gridThumbPx(columns),
                resumeMs = resumePositions[item.uriString] ?: 0L,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoCell(
    item: VideoItem,
    repository: VideoRepository,
    selected: Boolean,
    selectionMode: Boolean,
    aspect: Float = 1f,
    thumbSize: Int = 480,
    resumeMs: Long = 0L,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val thumb by rememberVideoThumbnail(repository, item, thumbSize)
    val selectionColor by animateGrayColor(MaterialTheme.colorScheme.primary.copy(alpha = if (selected) 0.28f else 0f))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(ContinuousRoundedShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        thumb?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Text(
            text = formatDuration(item.durationMs),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .background(Color.Black.copy(alpha = 0.55f), ContinuousRoundedShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )

        Box(Modifier.matchParentSize().background(selectionColor))

        // 继续播放进度条
        if (resumeMs > 0L && item.durationMs > 0L) {
            val fraction = (resumeMs.toFloat() / item.durationMs).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.Black.copy(alpha = 0.35f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }

        if (selectionMode) {
            SelectionCircle(
                selected = selected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            )
        }
    }
}

internal fun formatDuration(ms: Long): String {
    if (ms <= 0) return "--:--"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
