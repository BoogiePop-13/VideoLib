package com.local.videolib.ui

import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.ui.components.ContinuousRoundedShape
import com.local.videolib.ui.components.GrayTextButton as TextButton
import com.local.videolib.ui.components.OneUiHeaderSpacer
import com.local.videolib.ui.components.animateGrayColor
import com.local.videolib.ui.theme.VideoLibTheme

@Composable
internal fun VideosPane(
    items: List<VideoItem>,
    repository: VideoRepository,
    selection: Set<String>,
    selecting: Boolean,
    viewMode: Int,
    resumePositions: Map<String, Long>,
    scroll: LibraryScrollPosition,
    active: Boolean,
    header: @Composable () -> Unit,
    manageAccess: (() -> Unit)?,
    modifier: Modifier = Modifier,
    dateGroups: VideoDateGroups? = null,
    onOpen: (VideoItem) -> Unit,
    onLongPress: (VideoItem) -> Unit,
) {
    if (items.isEmpty()) {
        MessageBlock(
            modifier = modifier.fillMaxSize(),
            text = "没有找到视频",
            action = manageAccess?.let { "管理视频权限" },
            onAction = manageAccess ?: {},
        )
    } else LibraryViewTransition(viewMode, active, VideoRowCorner, modifier.then(scroll.trackMovement)) { layout ->
        if (layout != 2) {
            VideoGrid(
                items = items,
                repository = repository,
                selection = selection,
                columns = if (layout == 1) 2 else 3,
                selectionMode = selecting,
                resumePositions = resumePositions,
                state = scroll.gridFor(layout),
                header = header,
                dateGroups = dateGroups,
                modifier = Modifier.fillMaxSize(),
                topPadding = 0.dp,
                bottomPadding = 118.dp,
                onClick = onOpen,
                onLongClick = onLongPress,
            )
        } else {
            VideoList(
                items = items,
                repository = repository,
                selection = selection,
                resumePositions = resumePositions,
                state = scroll.list,
                header = header,
                dateGroups = dateGroups,
                selectionMode = selecting,
                modifier = Modifier.fillMaxSize(),
                topPadding = 0.dp,
                bottomPadding = 118.dp,
                onClick = onOpen,
                onLongClick = onLongPress,
            )
        }
    }
}

private val VideoRowCorner = 6.dp

@Composable
private fun VideoList(
    items: List<VideoItem>,
    repository: VideoRepository,
    selection: Set<String>,
    selectionMode: Boolean,
    state: LazyListState,
    resumePositions: Map<String, Long>,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    dateGroups: VideoDateGroups? = null,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    onClick: (VideoItem) -> Unit,
    onLongClick: (VideoItem) -> Unit,
) {
    LazyColumn(
        state = state,
        modifier = modifier,
        contentPadding = PaddingValues(top = topPadding, bottom = 8.dp + bottomPadding),
    ) {
        if (header != null) {
            item { header() }
        }
        fun LazyListScope.videoRows(videos: List<VideoItem>) {
            items(videos, key = { it.uriString }) { item ->
                VideoListRow(
                    item = item,
                    resumeMs = resumePositions[item.uriString] ?: 0L,
                    repository = repository,
                    selected = selection.contains(item.uriString),
                    selectionMode = selectionMode,
                    onClick = { onClick(item) },
                    onLongClick = { onLongClick(item) },
                )
            }
        }
        if (dateGroups == null) {
            videoRows(items)
        } else for ((date, videos) in dateGroups.sections) {
            item(key = videoDayHeadingKey(date)) { VideoDayHeading(date, Modifier.padding(horizontal = 16.dp)) }
            videoRows(videos)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoListRow(
    item: VideoItem,
    resumeMs: Long,
    repository: VideoRepository,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val thumb by rememberVideoThumbnail(repository, item, 300)
    val selectionColor by animateGrayColor(
        MaterialTheme.colorScheme.primary.copy(alpha = if (selected) 0.12f else 0f),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(selectionColor)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(50.dp)
                .libraryCover(item.uriString, VideoRowCorner)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            thumb?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            VideoResumeProgress(resumeMs, item.durationMs, Modifier.align(Alignment.BottomStart))
            if (selectionMode) {
                SelectionCircle(
                    selected = selected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f).libraryCaption().padding(start = 12.dp, end = 16.dp),
        ) {
            Text(
                text = item.name,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = formatDuration(item.durationMs),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatSize(item.sizeBytes),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The notice scrolls inside item zero, keeping media anchors at index + 1. */
@Composable
internal fun LibraryListHeader(height: IntState, manageAccess: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth()) {
        OneUiHeaderSpacer(height)
        if (manageAccess != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(ContinuousRoundedShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("仅能访问你选择的视频", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = manageAccess) { Text("管理", fontSize = 12.sp) }
            }
        }
    }
}

@Composable
internal fun VideoResumeProgress(resumeMs: Long, durationMs: Long, modifier: Modifier = Modifier) {
    if (resumeMs <= 0L || durationMs <= 0L) return
    val fraction = (resumeMs.toFloat() / durationMs).coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(3.dp).progressSemantics(fraction)
        .background(Color.Black.copy(alpha = 0.35f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(MaterialTheme.colorScheme.primary))
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 412, heightDp = 144)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 412, heightDp = 144)
@Composable
private fun LibraryListHeaderPreview() {
    VideoLibTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
            LibraryListHeader(remember { mutableIntStateOf(0) }) {}
            VideoResumeProgress(25000, 60000, Modifier.width(88.dp))
        }
    }
}
