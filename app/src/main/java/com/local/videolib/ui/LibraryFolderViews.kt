package com.local.videolib.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.local.videolib.R
import com.local.videolib.data.FolderItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.ui.components.ContinuousRoundedShape
import com.local.videolib.ui.theme.LocalMonetColorsEnabled

private const val FolderGridSidePaddingDp = 12
private const val FolderGridGapDp = 8
private val FolderCardCorner = 15.dp
private val FolderRowCorner = 10.dp
private val FolderCaptionGap = 4.dp
private val FolderCaptionBottomPadding = 4.dp

@Composable
internal fun FoldersPane(
    folders: List<FolderItem>,
    repository: VideoRepository,
    hiddenIds: Set<Long>,
    selectionMode: Boolean,
    selectedIds: Set<Long>,
    viewMode: Int,
    scroll: LibraryScrollPosition,
    active: Boolean,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onOpen: (FolderItem) -> Unit,
    onLongPress: (FolderItem) -> Unit,
) {
    LibraryViewTransition(
        viewMode = viewMode,
        active = active,
        listCorner = FolderRowCorner,
        modifier = modifier.then(scroll.trackMovement),
        gridCorner = FolderCardCorner,
        fadeOutCaptions = false,
    ) { layout ->
        if (layout != 2) {
            FolderGrid(
                folders = folders,
                repository = repository,
                hiddenIds = hiddenIds,
                selectionMode = selectionMode,
                selectedIds = selectedIds,
                columns = if (layout == 1) 2 else 3,
                state = scroll.gridFor(layout),
                header = header,
                modifier = Modifier.fillMaxSize(),
                bottomPadding = 118.dp,
                onOpen = onOpen,
                onLongPress = onLongPress,
            )
        } else {
            FolderRows(
                folders = folders,
                repository = repository,
                hiddenIds = hiddenIds,
                selectionMode = selectionMode,
                selectedIds = selectedIds,
                state = scroll.list,
                header = header,
                modifier = Modifier.fillMaxSize(),
                bottomPadding = 118.dp,
                onOpen = onOpen,
                onLongPress = onLongPress,
            )
        }
    }
}

@Composable
private fun FolderGrid(
    folders: List<FolderItem>,
    repository: VideoRepository,
    hiddenIds: Set<Long>,
    selectionMode: Boolean = false,
    selectedIds: Set<Long> = emptySet(),
    columns: Int = 3,
    state: LazyGridState,
    header: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    onOpen: (FolderItem) -> Unit,
    onLongPress: (FolderItem) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = FolderGridSidePaddingDp.dp,
            top = topPadding,
            end = FolderGridSidePaddingDp.dp,
            bottom = 12.dp + bottomPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(FolderGridGapDp.dp),
        verticalArrangement = Arrangement.spacedBy(FolderGridGapDp.dp),
    ) {
        if (header != null) {
            item(span = { GridItemSpan(maxLineSpan) }) { header() }
        }
        items(folders, key = { it.id }) { folder ->
            FolderCard(
                columns = columns,
                folder = folder,
                repository = repository,
                hidden = folder.id in hiddenIds,
                selectionMode = selectionMode,
                selected = folder.id in selectedIds,
                onOpen = { onOpen(folder) },
                onLongPress = { onLongPress(folder) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderCard(
    columns: Int,
    folder: FolderItem,
    repository: VideoRepository,
    hidden: Boolean,
    selected: Boolean,
    selectionMode: Boolean = false,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val coverSize = gridThumbPx(columns, FolderGridSidePaddingDp, FolderGridGapDp)
    val thumb by rememberVideoThumbnail(repository, folder.cover, coverSize)
    val hasCover = folder.cover != null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(5f / 6f)
            .clip(ContinuousRoundedShape(FolderCardCorner))
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .libraryCover(folder.id, FolderCardCorner)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (!hasCover) {
                Box(Modifier.matchParentSize().padding(bottom = 44.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lucide_folder),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            thumb?.let {
                FolderCoverImage(it, folder.name, Modifier.matchParentSize())
            }
            if (selectionMode) {
                SelectionCircle(
                    selected = selected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                )
            }
            if (hidden) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.55f), ContinuousRoundedShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(text = "已隐藏", color = Color.White, fontSize = 11.sp)
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, bottom = FolderCaptionBottomPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.libraryFolderCaption(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FolderCaptionGap),
            ) {
                Text(
                    text = folder.name,
                    color = if (hasCover) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = folder.count.toString(),
                    color = if (hasCover) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FolderRows(
    folders: List<FolderItem>,
    repository: VideoRepository,
    selectionMode: Boolean,
    selectedIds: Set<Long>,
    hiddenIds: Set<Long>,
    state: LazyListState,
    header: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    onOpen: (FolderItem) -> Unit,
    onLongPress: (FolderItem) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val monetEnabled = LocalMonetColorsEnabled.current
    val nameColor = if (monetEnabled) colors.primary else colors.onSurface
    val countColor = if (monetEnabled) {
        val canvas = if (isSystemInDarkTheme()) colors.surface else colorResource(R.color.library_light_canvas)
        remember(colors.primary, colors.onSurfaceVariant, canvas) {
            // Soften the count against the actual canvas while keeping small text readable.
            val minimumAlpha = ColorUtils.calculateMinimumAlpha(colors.primary.toArgb(), canvas.toArgb(), 4.5f)
            if (minimumAlpha < 0) colors.onSurfaceVariant
            else colors.primary.copy(alpha = maxOf(0.62f, minimumAlpha / 255f)).compositeOver(canvas)
        }
    } else colors.onSurfaceVariant

    LazyColumn(
        state = state,
        modifier = modifier,
        contentPadding = PaddingValues(top = topPadding, bottom = 8.dp + bottomPadding),
    ) {
        if (header != null) {
            item { header() }
        }
        items(folders, key = { it.id }) { folder ->
            FolderRow(
                folder = folder,
                repository = repository,
                selectionMode = selectionMode,
                selected = folder.id in selectedIds,
                hidden = folder.id in hiddenIds,
                nameColor = nameColor,
                countColor = if (folder.id in hiddenIds) colors.primary else countColor,
                onOpen = { onOpen(folder) },
                onLongPress = { onLongPress(folder) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    folder: FolderItem,
    repository: VideoRepository,
    selectionMode: Boolean,
    selected: Boolean,
    hidden: Boolean,
    nameColor: Color,
    countColor: Color,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val thumb by rememberVideoThumbnail(repository, folder.cover, 300)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .libraryCover(folder.id, FolderRowCorner)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (folder.cover == null) Icon(
                painter = painterResource(R.drawable.ic_lucide_folder), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp).align(Alignment.Center),
            )
            thumb?.let {
                FolderCoverImage(it, folder.name, Modifier.matchParentSize())
            }
            if (selectionMode) {
                SelectionCircle(
                    selected = selected,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                )
            }
        }
        Box(Modifier.weight(1f).padding(start = 12.dp, end = 16.dp)) {
            Column(
                modifier = Modifier.libraryFolderCaption(),
                verticalArrangement = Arrangement.spacedBy(FolderCaptionGap),
            ) {
                Text(
                    text = folder.name,
                    color = nameColor,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = (if (hidden) "已隐藏 · " else "") + folder.count.toString(),
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = countColor,
                )
            }
        }
    }
}
