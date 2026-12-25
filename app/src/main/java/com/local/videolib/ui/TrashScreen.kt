package com.local.videolib.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import com.local.videolib.ui.components.animateGrayColor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.videolib.R
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.ui.components.*
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrashScreen(manager: MediaManagementViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { VideoRepository.getInstance(context) }
    val haze = rememberHazeState()
    val editPillBottomSpacing = dimensionResource(R.dimen.trash_edit_pill_bottom_spacing)
    val list = rememberLazyListState()
    val videos = manager.trash
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(videos) { selected = selected.intersect(videos.mapTo(HashSet()) { it.uriString }) }
    fun cancelSelection() { selecting = false; selected = emptySet() }
    fun toggle(video: VideoItem) {
        selecting = true
        selected = if (video.uriString in selected) selected - video.uriString else selected + video.uriString
    }
    BackHandler { if (selecting) cancelSelection() else onBack() }
    val atTop by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset <= 2 } }
    val elevation by animateFloatAsState(if (atTop) 0f else 10f, tween(220), label = "trashToolbarElevation")
    val toolbarWidth by animateDpAsState(if (selecting) 116.dp else 76.dp, tween(220), label = "trashToolbarWidth")
    val allSelected = videos.isNotEmpty() && selected.containsAll(videos.map { it.uriString })

    OneUiCollapsingPage(
        title = if (selecting) "${selected.size} 已选择" else "回收站",
        subtitle = if (selecting) "" else "${videos.size} 个视频",
        pageKey = "trash",
        scrollOffset = { if (list.firstVisibleItemIndex > 0) Int.MAX_VALUE else list.firstVisibleItemScrollOffset },
        onBack = if (selecting) null else onBack,
        hazeState = haze,
        scrollState = if (videos.isEmpty()) null else list,
        actions = {
            LibraryPillSurface(haze, ContinuousRoundedShape(22.dp), Modifier.width(toolbarWidth).height(44.dp),
                shadowElevation = elevation.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    if (selecting) LibrarySelectionTools(allSelected, {
                        selected = if (allSelected) emptySet() else videos.mapTo(HashSet()) { it.uriString }
                    }, ::cancelSelection)
                    else Text("选择", color = animateGrayColor(Color.Black.copy(alpha = if (videos.isEmpty()) 0.3f else 1f)).value,
                        fontSize = 14.sp, modifier = Modifier.clickable(enabled = videos.isNotEmpty()) {
                            selecting = true
                        }.padding(horizontal = 12.dp, vertical = 10.dp))
                }
            }
        },
    ) { headerPadding, _ ->
        Box(Modifier.fillMaxSize()) {
            Surface(Modifier.fillMaxSize().hazeSource(haze), color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(state = list, contentPadding = PaddingValues(bottom = 118.dp)) {
                        item(key = "header") { OneUiHeaderSpacer(headerPadding) }
                        item(key = "info") {
                            Text("视频会在系统规定的到期时间后自动清理", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                        }
                        items(videos, key = { it.uriString }) { video ->
                            TrashVideoRow(video, repository, selecting, video.uriString in selected) { toggle(video) }
                        }
                    }
                    if (videos.isEmpty()) OneUiEmptyContent(Modifier.fillMaxSize()) {
                        if (manager.trashLoading) OneUiLoadingIndicator()
                        else Text("回收站为空", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            AnimatedVisibility(selecting, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = editPillBottomSpacing),
                enter = slideInVertically(tween(240)) { it / 6 },
                exit = slideOutVertically(tween(180)) { it / 6 },
            ) {
                // Fade the material separately so a rectangular alpha layer cannot clip its outer shadow.
                val opacity by transition.animateFloat(
                    transitionSpec = { tween(if (targetState == EnterExitState.Visible) 200 else 140) },
                    label = "trashEditPillOpacity",
                ) { if (it == EnterExitState.Visible) 1f else 0f }
                LibraryPillSurface(
                    haze, ContinuousRoundedShape(36.dp), Modifier.width(EditPillWidth).height(EditPillHeight),
                    opacity = opacity,
                ) {
                    val selectedVideos = remember(videos, selected) { videos.filter { it.uriString in selected } }
                    val enabled = selectedVideos.isNotEmpty() && !manager.busy && manager.systemRequest == null
                    Box(Modifier.matchParentSize().graphicsLayer { alpha = opacity }) {
                        EditPillContent(listOf(
                            EditPillAction("恢复", R.drawable.ic_lucide_reset, enabled) {
                                manager.dialog = ManagementDialog.TrashConfirmation(SystemMediaAction.RESTORE, selectedVideos)
                            },
                            EditPillAction("永久删除", R.drawable.ic_lucide_trash, enabled) {
                                manager.dialog = ManagementDialog.TrashConfirmation(SystemMediaAction.DELETE, selectedVideos)
                            },
                        ))
                    }
                }
            }
        }
    }
    MediaManagementDialogs(manager, haze)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashVideoRow(video: VideoItem, repository: VideoRepository, selecting: Boolean, selected: Boolean, onToggle: () -> Unit) {
    val thumbnail by rememberVideoThumbnail(repository, video, 300)
    val selectionColor by animateGrayColor(MaterialTheme.colorScheme.primary.copy(alpha = if (selected) 0.12f else 0f))
    Row(Modifier.fillMaxWidth().semantics { this.selected = selected }.background(selectionColor)
        .combinedClickable(onClick = onToggle, onLongClick = onToggle)
        .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(88.dp).height(50.dp).clip(ContinuousRoundedShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center) {
            val image = thumbnail
            if (image != null) Image(image.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(painterResource(R.drawable.ic_lucide_play), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
            if (selecting) SelectionCircle(selected, modifier = Modifier.align(Alignment.TopStart).padding(4.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(video.name, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val expires = video.expiresAtSeconds?.let { DateFormat.getDateInstance().format(Date(it * 1000L)) }
            Text(if (expires == null) "由系统安排清理" else "$expires 后自动清理", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

