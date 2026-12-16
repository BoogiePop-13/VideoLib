package com.local.videolib.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.videolib.R
import com.local.videolib.data.FolderItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.ui.components.ContinuousRoundedShape

private val FolderRowCorner = 8.dp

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
    LibraryViewTransition(viewMode, active, FolderRowCorner, modifier.then(scroll.trackMovement)) { layout ->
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
            start = 16.dp,
            top = topPadding,
            end = 16.dp,
            bottom = 12.dp + bottomPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
    columns: Int = 3,
    folder: FolderItem,
    repository: VideoRepository,
    hidden: Boolean,
    selected: Boolean,
    selectionMode: Boolean = false,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val coverSize = gridThumbPx(columns)
    val thumb by rememberVideoThumbnail(repository, folder.cover, coverSize)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedShape(12.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .libraryCover(folder.id, 18.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (folder.cover == null) Icon(
                painter = painterResource(R.drawable.ic_lucide_folder), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp).align(Alignment.Center),
            )
            thumb?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = folder.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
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
        Column(Modifier.libraryCaption(besideCover = false)) {
            Text(
                text = folder.name,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
            )
            Text(
                text = "${folder.count} · ${folder.relativePath.trimEnd('/')}",
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
            )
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
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val thumb by rememberVideoThumbnail(repository, folder.cover, 300)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .libraryCover(folder.id, FolderRowCorner)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (folder.cover == null) Icon(
                painter = painterResource(R.drawable.ic_lucide_folder), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp).align(Alignment.Center),
            )
            thumb?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = folder.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (selectionMode) {
                SelectionCircle(
                    selected = selected,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).libraryCaption().padding(start = 12.dp, end = 16.dp),
        ) {
            Text(
                text = folder.name,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = (if (hidden) "已隐藏 · " else "") + "${folder.count} · ${folder.relativePath.trimEnd('/')}",
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (hidden) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
