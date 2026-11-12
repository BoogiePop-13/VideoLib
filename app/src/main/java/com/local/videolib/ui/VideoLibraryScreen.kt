package com.local.videolib.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ActivityNotFoundException
import android.os.Build
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import com.local.videolib.ui.components.ContinuousPillShape
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import com.local.videolib.ui.components.GrayButton as Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.local.videolib.ui.components.GrayIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import com.local.videolib.ui.components.GrayTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.local.videolib.R
import com.local.videolib.ui.components.LibraryPillSelectionColor
import com.local.videolib.ui.components.animateGrayColor
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.components.EditPillAction
import com.local.videolib.ui.components.EditPillContent
import com.local.videolib.ui.components.rememberPillMenuMorphState
import com.local.videolib.ui.components.capturePillMenuContent
import com.local.videolib.ui.components.EditPillHeight
import com.local.videolib.ui.components.EditPillWidth
import com.local.videolib.ui.components.LibraryBackPill
import com.local.videolib.ui.components.LibrarySelectionTools
import com.local.videolib.ui.components.LibraryInputPill
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityOptionsCompat
import com.local.videolib.data.FolderItem
import com.local.videolib.data.HiddenFolderStore
import com.local.videolib.data.LibrarySelection
import com.local.videolib.data.singleVideoForEditing
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.SortOption
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.player.PlayerActivity
import com.local.videolib.ui.components.LibraryDropdownMenu
import com.local.videolib.ui.components.LibraryDropdownMenuItem

private fun viewIconRes(mode: Int) = when (mode) {
    0 -> R.drawable.ic_lucide_grid
    1 -> R.drawable.ic_lucide_columns
    else -> R.drawable.ic_lucide_list
}

private val HeaderHeight = 64.dp

// 右上角药丸的统一尺寸：普通态 3 个 36dp 图标 + 左右各 4dp 内边距 = 116dp
private val TopPillIconButton = 36.dp
private val TopPillWidth = TopPillIconButton * 3 + 8.dp
private val TopPillHeight = 44.dp
private val TopPillShape = ContinuousRoundedShape(22.dp)

private const val ACCESS_NONE = 0
private const val ACCESS_PARTIAL = 1
private const val ACCESS_FULL = 2
private val AccentGray = Color(0xFF6B7280)
private val AccentGrayText = Color(0xFF1F2937)

private fun LazyGridState.isAtTop(): Boolean =
    firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset <= 2

private fun LazyListState.isAtTop(): Boolean =
    firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset <= 2

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoLibraryScreen() {
    val context = LocalContext.current

    val repository = remember { VideoRepository.getInstance(context.applicationContext) }

    val controller: LibraryViewModel = viewModel()
    val manager: MediaManagementViewModel = viewModel()
    val hazeState = rememberHazeState()
    val editMenuMorph = rememberPillMenuMorphState()
    val managementMenuOpen = manager.dialog is ManagementDialog.VideoMenu || manager.dialog is ManagementDialog.FolderMenu
    val renaming = manager.dialog is ManagementDialog.RenameVideo || manager.dialog is ManagementDialog.RenameFolder

    // 三态权限：完全访问 / 仅选中项（Android 14+）/ 无权限
    fun currentAccess(): Int {
        val full = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VIDEO,
        ) == PackageManager.PERMISSION_GRANTED
        if (full) return ACCESS_FULL
        val partial = Build.VERSION.SDK_INT >= 34 && ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        ) == PackageManager.PERMISSION_GRANTED
        return if (partial) ACCESS_PARTIAL else ACCESS_NONE
    }

    var access by remember { mutableIntStateOf(currentAccess()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { access = currentAccess() }

    fun requestMediaAccess() {
        val perms = buildList {
            add(Manifest.permission.READ_MEDIA_VIDEO)
            if (Build.VERSION.SDK_INT >= 34) {
                add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(Unit) {
        if (access == ACCESS_NONE) requestMediaAccess()
    }
    LaunchedEffect(access) {
        if (access != ACCESS_NONE && controller.videos.isEmpty()) controller.load()
    }

    var tab by remember { mutableIntStateOf(0) }
    val viewMode = controller.viewMode
    var searchActive by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var folderSelecting by remember { mutableStateOf(false) }
    var folderSelection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val folderCandidates = controller.filteredFolderIds
    val scopedFolderSelection = remember(folderSelection, folderCandidates) {
        folderSelection.intersect(folderCandidates)
    }
    var pendingAnchorId by remember { mutableStateOf<Long?>(null) }
    val videoGridState = rememberLazyGridState()
    val videoListState = rememberLazyListState()
    val folderGridState = rememberLazyGridState()
    val folderListState = rememberLazyListState()
    val folderVideosGridState = rememberLazyGridState()
    val folderVideosListState = rememberLazyListState()

    val prefsStore = remember { PrefsStore(context.applicationContext) }
    var longPressSpeed by remember { mutableStateOf(prefsStore.longPressSpeedEnabled) }

    var editorOpening by rememberSaveable { mutableStateOf(false) }
    val videoEditorLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        editorOpening = false
        // Studio may report cancellation even after saving a copy; always refresh on return.
        controller.refreshAfterVideoEditing()
    }

    val selection = controller.selection
    val editTarget = remember(selection, controller.filteredVideos) {
        singleVideoForEditing(controller.filteredVideos, selection)
    }

    fun editSelectedVideo() {
        val video = editTarget ?: return
        if (editorOpening) return
        fun showUnavailable() {
            editorOpening = false
            Toast.makeText(context, "无法打开三星视频编辑器，请确认已安装并启用", Toast.LENGTH_SHORT).show()
        }
        try {
            val intent = SamsungVideoEditor.intentFor(context, video.uri)
            if (intent == null) {
                showUnavailable()
                return
            }
            editorOpening = true
            // Keep the library in place until Studio draws, then use a short, gentle entrance.
            // https://developer.android.com/reference/androidx/core/app/ActivityOptionsCompat#makeCustomAnimation(android.content.Context,int,int)
            videoEditorLauncher.launch(intent, ActivityOptionsCompat.makeCustomAnimation(
                context, R.anim.editor_enter, R.anim.editor_library_hold,
            ))
        } catch (_: ActivityNotFoundException) {
            showUnavailable()
        } catch (_: SecurityException) {
            showUnavailable()
        }
    }
    val folder = controller.currentFolder
    val statusBarTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()

    // 直接读取列表滚动状态：滚回顶部即重新与顶部区域重合
    val atTop = when {
        folder != null || tab == 0 ->
            if (viewMode != 2) {
                if (folder != null) folderVideosGridState.isAtTop() else videoGridState.isAtTop()
            } else {
                if (folder != null) folderVideosListState.isAtTop() else videoListState.isAtTop()
            }

        else ->
            if (viewMode != 2) folderGridState.isAtTop() else folderListState.isAtTop()
    }
    // 贴顶时药丸与顶部区域"重合"（无阴影、同色），一旦滚动就浮起来
    val elevation by animateFloatAsState(
        targetValue = if (atTop) 0f else 10f,
        animationSpec = tween(220),
        label = "pillElevation",
    )

    BackHandler(enabled = renaming || selecting || folderSelecting || searchActive || folder != null) {
        when {
            renaming -> manager.dialog = null
            selecting -> {
                selecting = false
                controller.clearSelection()
            }
            folderSelecting -> {
                folderSelecting = false
                folderSelection = emptySet()
            }
            searchActive -> {
                searchActive = false
                controller.updateQuery("")
            }

            folder != null -> controller.closeFolder()
        }
    }

    LaunchedEffect(folder?.id) {
        if (folder != null) {
            folderVideosGridState.scrollToItem(0)
            folderVideosListState.scrollToItem(0)
        }
    }

    LaunchedEffect(controller.sort) {
        val anchor = pendingAnchorId
        if (anchor != null) {
            val index = controller.visibleVideos.indexOfFirst { it.id == anchor }
            if (index > 0) {
                if (viewMode == 2) videoListState.scrollToItem(index) else videoGridState.scrollToItem(index)
            }
            pendingAnchorId = null
        }
    }

    // 滚动接近底部时追加下一页
    val activeGridState = if (folder != null) folderVideosGridState else videoGridState
    val activeListState = if (folder != null) folderVideosListState else videoListState
    LaunchedEffect(activeGridState, activeListState, viewMode, tab) {
        snapshotFlow {
            if (viewMode == 2) {
                activeListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            } else {
                activeGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            }
        }.collect { last ->
            if (last >= controller.visibleVideos.size - 6) controller.loadMore()
        }
    }


    // 从播放器返回时刷新"继续播放"进度条
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) controller.setLibraryActive(true)
            if (event == Lifecycle.Event.ON_STOP) controller.setLibraryActive(false)
            if (event == Lifecycle.Event.ON_RESUME) {
                access = currentAccess()
                if (access != ACCESS_NONE) controller.load()
                controller.refreshResumePositions()
                controller.syncSettingsFromPrefs()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.setLibraryActive(false)
        }
    }

    val pagerState = rememberPagerState(initialPage = tab) { 2 }
    LaunchedEffect(tab) {
        if (pagerState.currentPage != tab) pagerState.animateScrollToPage(tab)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != tab) tab = page
        }
    }

    val videoSelectionTitle = if (selecting) "${selection.size} 已选择" else null
    val folderSelectionTitle = if (folderSelecting) "${scopedFolderSelection.size} 已选择" else null

    val showSearch = searchActive && !selecting && !folderSelecting
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(showSearch, renaming) {
        if (!showSearch && !renaming) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }
    val contentTopPadding = 0.dp

    // 纯白：页面层与悬浮层统一
    val pageBrush: Brush = SolidColor(MaterialTheme.colorScheme.surface)
    // 悬浮药丸共用独立的磨砂层

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding).background(pageBrush)) {
            when {
                access == ACCESS_NONE -> MessageBlock(
                    modifier = Modifier.fillMaxSize(),
                    text = "需要访问本机视频的权限",
                    action = "去授权",
                    onAction = { requestMediaAccess() },
                )

                controller.loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                else -> {
                    val contentModifier = Modifier.fillMaxSize()

                    // 悬浮药丸共用页面内容采样；药丸本身放在采样层外
                    // push 转场进度：0 = 视频库，1 = 文件夹页
                    val folderSlide by animateFloatAsState(
                        targetValue = if (folder != null) 1f else 0f,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "folderSlide",
                    )
                    // 滑出动画期间保留上一份文件夹内容，避免内容提前变回视频库
                    var folderSnapshot by remember { mutableStateOf<FolderItem?>(null) }
                    var folderItemsSnapshot by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
                    LaunchedEffect(folder?.id) {
                        val opened = folder
                        if (opened != null) {
                            folderSnapshot = opened
                            folderItemsSnapshot = controller.visibleVideos
                        }
                    }
                    val slidingFolder = folder ?: folderSnapshot

                    // 底层：视频库整页，文件夹打开时向左滑出
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { translationX = -folderSlide * size.width },
                    ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(hazeState)
                            // 页面底色参与采样，顶部和底部药丸自身不进入采样。
                            .background(MaterialTheme.colorScheme.surface),
                        userScrollEnabled = folder == null && selection.isEmpty() && !folderSelecting,
                        beyondViewportPageCount = 1,
                    ) { currentTab ->
                    if (currentTab == 0) {
                        VideosPane(
                            items = if (folder == null) controller.visibleVideos else controller.allVisibleVideos,
                            repository = repository,
                            selection = selection,
                            selecting = selecting,
                            viewMode = viewMode,
                            resumePositions = controller.resumePositions,
                            gridState = videoGridState,
                            listState = videoListState,
                            gridHeader = {
                                LibraryTitleHeader("视频", "${controller.allVisibleCount} 个视频", false, 0.dp,
                                    selectionTitle = videoSelectionTitle.takeIf { folder == null })
                            },
                            listHeader = {
                                LibraryTitleHeader("视频", "${controller.allVisibleCount} 个视频", false, 16.dp,
                                    selectionTitle = videoSelectionTitle.takeIf { folder == null })
                            },
                            modifier = contentModifier,
                            onOpen = { item -> if (selecting) controller.toggle(item) else PlayerActivity.start(context, item) },
                            onLongPress = { item -> selecting = true; controller.toggle(item) },
                        )
                    } else {
                        val folders = controller.filteredFolders
                        if (folders.isEmpty()) {
                            MessageBlock(
                                modifier = Modifier.fillMaxSize(),
                                text = "没有找到文件夹",
                                action = null,
                                onAction = {},
                            )
                        } else if (viewMode != 2) {
                            FolderGrid(
                                folders = folders,
                                repository = repository,
                                columns = if (viewMode == 1) 2 else 3,
                                selectionMode = folderSelecting,
                                selectedIds = scopedFolderSelection,
                                hiddenIds = controller.hiddenIds,
                                state = folderGridState,
                                header = {
                                    LibraryTitleHeader("文件夹", "${controller.filteredFolders.size} 个文件夹", false, 0.dp,
                                        selectionTitle = folderSelectionTitle)
                                },
                                modifier = contentModifier,
                                topPadding = contentTopPadding,
                                bottomPadding = 118.dp,
                                onOpen = { f -> if (folderSelecting) folderSelection = if (f.id in scopedFolderSelection) scopedFolderSelection - f.id else scopedFolderSelection + f.id else controller.openFolder(f) },
                                onLongPress = { f -> folderSelecting = true; folderSelection = setOf(f.id) },
                            )
                        } else {
                            FolderRows(
                                folders = folders,
                                repository = repository,
                                selectionMode = folderSelecting,
                                selectedIds = scopedFolderSelection,
                                state = folderListState,
                                header = {
                                    LibraryTitleHeader("文件夹", "${controller.filteredFolders.size} 个文件夹", false, 16.dp,
                                        selectionTitle = folderSelectionTitle)
                                },
                                hiddenIds = controller.hiddenIds,
                                modifier = contentModifier,
                                topPadding = contentTopPadding,
                                bottomPadding = 118.dp,
                                onOpen = { f -> if (folderSelecting) folderSelection = if (f.id in scopedFolderSelection) scopedFolderSelection - f.id else scopedFolderSelection + f.id else controller.openFolder(f) },
                                onLongPress = { f -> folderSelecting = true; folderSelection = setOf(f.id) },
                            )
                        }
                    }

                    }


                        // 视频库自己的顶部药丸：随页面一起左移
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                                .padding(top = 12.dp, end = 16.dp),
                        ) {
                            HeaderContent(
                                selecting = selecting,
                                folder = null,
                                tab = tab,
                                controller = controller,
                                onCreateFolder = { manager.dialog = ManagementDialog.CreateFolder },
                                onOpenTrash = { TrashActivity.start(context) },
                                viewMode = viewMode,
                                onCycleView = { controller.cycleViewMode() },
                                searchActive = searchActive,
                                onSearchToggle = {
                                    searchActive = !searchActive
                                    if (!searchActive) controller.updateQuery("")
                                },
                                onSettings = { context.startActivity(android.content.Intent(context, com.local.videolib.ui.settings.SettingsActivity::class.java)) },
                                onSelectAll = controller::toggleSelectAll,
                                onExitSelection = {
                                    selecting = false
                                    controller.clearSelection()
                                },
                                folderSelecting = folderSelecting,
                                folderSelection = scopedFolderSelection,
                                onSelectAllFolders = {
                                    folderSelection = LibrarySelection.toggleAll(scopedFolderSelection, folderCandidates)
                                },
                                onExitFolderSelection = {
                                    folderSelecting = false
                                    folderSelection = emptySet()
                                },
                                onCloseFolder = { controller.closeFolder() },
                                elevation = elevation,
                                hazeState = hazeState,
                            )
                        }

                    }

                    // 文件夹页：标准 push 转场，整页（标题 + 网格 + 药丸）从右侧滑入
                    if (folder != null || folderSlide > 0.001f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { translationX = (1f - folderSlide) * size.width },
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxSize().hazeSource(hazeState),
                                color = MaterialTheme.colorScheme.surface,
                            ) {
                                VideosPane(
                                    items = if (folder != null) controller.visibleVideos else folderItemsSnapshot,
                                    repository = repository,
                                    selection = selection,
                                    selecting = selecting,
                                    viewMode = viewMode,
                                    resumePositions = controller.resumePositions,
                                    gridState = folderVideosGridState,
                                    listState = folderVideosListState,
                                    gridHeader = {
                                        LibraryTitleHeader(
                                            title = slidingFolder?.name ?: "",
                                            subtitle = "${if (folder != null) controller.totalVisibleCount else folderItemsSnapshot.size} 个视频",
                                            reserveBackSpace = !selecting,
                                            horizontalPadding = 0.dp,
                                            selectionTitle = videoSelectionTitle,
                                        )
                                    },
                                    listHeader = {
                                        LibraryTitleHeader(
                                            title = slidingFolder?.name ?: "",
                                            subtitle = "${if (folder != null) controller.totalVisibleCount else folderItemsSnapshot.size} 个视频",
                                            reserveBackSpace = !selecting,
                                            horizontalPadding = 16.dp,
                                            selectionTitle = videoSelectionTitle,
                                        )
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                    onOpen = { item -> if (selecting) controller.toggle(item) else PlayerActivity.start(context, item) },
                                    onLongPress = { item -> selecting = true; controller.toggle(item) },
                                )
                            }
                            // 返回按钮与右侧药丸同处采样层外，随文件夹转场并在滚动时悬浮。
                            if (!selecting) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                                        .padding(top = 12.dp, start = 16.dp),
                                ) {
                                    LibraryBackPill(hazeState, elevation.dp, controller::closeFolder)
                                }
                            }
                            // 文件夹页自己的顶部药丸：随页面一起滑入
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                                .padding(top = 12.dp, end = 16.dp),
                        ) {
                            HeaderContent(
                                selecting = selecting,
                                folder = slidingFolder,
                                tab = tab,
                                controller = controller,
                                onCreateFolder = { manager.dialog = ManagementDialog.CreateFolder },
                                onOpenTrash = { TrashActivity.start(context) },
                                viewMode = viewMode,
                                onCycleView = { controller.cycleViewMode() },
                                searchActive = searchActive,
                                onSearchToggle = {
                                    searchActive = !searchActive
                                    if (!searchActive) controller.updateQuery("")
                                },
                                onSettings = { context.startActivity(android.content.Intent(context, com.local.videolib.ui.settings.SettingsActivity::class.java)) },
                                onSelectAll = controller::toggleSelectAll,
                                onExitSelection = {
                                    selecting = false
                                    controller.clearSelection()
                                },
                                folderSelecting = folderSelecting,
                                folderSelection = scopedFolderSelection,
                                onSelectAllFolders = {
                                    folderSelection = LibrarySelection.toggleAll(scopedFolderSelection, folderCandidates)
                                },
                                onExitFolderSelection = {
                                    folderSelecting = false
                                    folderSelection = emptySet()
                                },
                                onCloseFolder = { controller.closeFolder() },
                                elevation = elevation,
                                hazeState = hazeState,
                            )
                        }
                        }
                    }



                    // 毛玻璃背景保持在内容动画之外，避免旧、新采样层交叉淡入时闪白。
                    // Only inline inputs follow IME insets; a dialog owns its own keyboard avoidance.
                    if (renaming) Box(Modifier.fillMaxSize().clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) { manager.dialog = null })
                    if (manager.dialog !is ManagementDialog.VideoDetails) BoxWithConstraints(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .then(if (showSearch || renaming) Modifier.imePadding() else Modifier)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    ) {
                        val pillMode = when {
                            renaming -> "rename"
                            folderSelecting -> "folder"
                            selecting -> "selection"
                            showSearch -> "search"
                            folder != null -> "none"
                            else -> "tabs"
                        }
                        val pillWidth by animateDpAsState(
                            targetValue = when (pillMode) {
                                "folder", "selection" -> EditPillWidth
                                "search", "rename" -> maxWidth
                                else -> 232.dp
                            },
                            animationSpec = tween(240),
                            label = "bottomPillWidth",
                        )
                        val pillOpacity by animateFloatAsState(
                            targetValue = if (pillMode == "none") 0f else 1f,
                            animationSpec = tween(if (pillMode == "none") 140 else 200),
                            label = "bottomPillOpacity",
                        )
                        val pillHeight by animateDpAsState(
                            targetValue = if (pillMode == "folder" || pillMode == "selection") EditPillHeight else 56.dp,
                            animationSpec = tween(240), label = "bottomPillHeight",
                        )
                        LibraryPillSurface(
                            hazeState = hazeState,
                            shape = ContinuousRoundedShape(pillHeight / 2),
                            modifier = Modifier.align(Alignment.Center).width(pillWidth).height(pillHeight),
                            opacity = pillOpacity,
                            morphState = editMenuMorph, morphExpanded = managementMenuOpen, captureMorphContent = false,
                        ) { }
                        AnimatedContent(
                            targetState = pillMode,
                            transitionSpec = {
                                ((fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 6 }) togetherWith
                                    (fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 6 }))
                                    .using(SizeTransform(clip = false))
                            },
                            label = "bottomPill",
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth().height(84.dp).graphicsLayer {
                                alpha = if (editMenuMorph.overlayReady && (managementMenuOpen || editMenuMorph.popupVisible)) 0f else 1f
                            },
                        ) { mode ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                when (mode) {
                                    "none" -> Unit
                                    "rename" -> RenamePill(manager, active = renaming)
                                    "search" -> SearchBar(
                                        query = controller.query,
                                        onQueryChange = controller::updateQuery,
                                        active = showSearch,
                                    )
                                    "folder" -> {
                                        val selectedFolders = controller.filteredFolders.filter { it.id in scopedFolderSelection }
                                        val allHidden = selectedFolders.isNotEmpty() &&
                                            selectedFolders.all { controller.isHidden(it) }
                                        val entries = buildList {
                                            add(
                                                EditPillAction(
                                                    if (allHidden) "显示" else "隐藏",
                                                    R.drawable.ic_lucide_eye_off,
                                                    enabled = selectedFolders.isNotEmpty(),
                                                ) {
                                                    if (allHidden) {
                                                        selectedFolders.forEach { controller.unhideFolder(it) }
                                                    } else {
                                                        selectedFolders.forEach { controller.hideFolder(it) }
                                                    }
                                                    folderSelecting = false
                                                    folderSelection = emptySet()
                                                },
                                            )
                                            add(
                                                EditPillAction("重命名", R.drawable.ic_lucide_pencil, enabled = selectedFolders.size == 1) {
                                                    selectedFolders.singleOrNull()?.let { one ->
                                                        manager.dialog = ManagementDialog.RenameFolder(one, controller.videos.filter { it.bucketId == one.id })
                                                    }
                                                },
                                            )
                                            add(
                                                EditPillAction("删除", R.drawable.ic_lucide_trash, enabled = selectedFolders.isNotEmpty()) {
                                                    manager.dialog = ManagementDialog.RemoveFolders(selectedFolders, controller.videos.filter { it.bucketId in scopedFolderSelection })
                                                },
                                            )
                                            add(EditPillAction("更多", R.drawable.ic_lucide_more, enabled = selectedFolders.isNotEmpty()) {
                                                manager.dialog = ManagementDialog.FolderMenu(selectedFolders, controller.videos.filter { it.bucketId in scopedFolderSelection })
                                            })
                                        }
                                        EditPillContent(actions = entries,
                                            modifier = if (mode == pillMode) Modifier.capturePillMenuContent(editMenuMorph) else Modifier,
                                        ) { MediaManagementMenu(manager, hazeState, editMenuMorph, active = mode == pillMode) }
                                    }

                                    "selection" -> EditPillContent(
                                        modifier = if (mode == pillMode) Modifier.capturePillMenuContent(editMenuMorph) else Modifier,
                                        actions = listOf(
                                            EditPillAction("分享", R.drawable.ic_lucide_share, enabled = selection.isNotEmpty()) {
                                                shareVideos(context, controller.selectedUris())
                                            },
                                            EditPillAction("编辑", R.drawable.ic_lucide_pencil, enabled = editTarget != null && !editorOpening, loading = editorOpening) {
                                                editSelectedVideo()
                                            },
                                            EditPillAction("删除", R.drawable.ic_lucide_trash, enabled = selection.isNotEmpty()) {
                                                manager.request(SystemMediaAction.TRASH, controller.filteredVideos.filter { it.id in selection })
                                            },
                                            EditPillAction("更多", R.drawable.ic_lucide_more, enabled = selection.isNotEmpty()) {
                                                manager.dialog = ManagementDialog.VideoMenu(controller.filteredVideos.filter { it.id in selection })
                                            },
                                        ),
                                    ) { MediaManagementMenu(manager, hazeState, editMenuMorph, active = mode == pillMode) }

                                    else -> {
                                        if (folder == null) {
                                            PillEntries(
                                                entries = listOf(
                                                    PillEntry("视频", active = tab == 0) { tab = 0 },
                                                    PillEntry("文件夹", active = tab == 1) { tab = 1 },
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }


                    if (access == ACCESS_PARTIAL) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = statusBarTop + HeaderHeight + 20.dp)
                                .padding(horizontal = 12.dp)
                                .clip(ContinuousRoundedShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "仅能访问你选择的视频",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { requestMediaAccess() }) {
                                Text("管理", fontSize = 12.sp)
                            }
                        }
                    }

                }
            }
        }
    }

    MediaManagementDialogs(manager, hazeState, controller.folders, controller.currentFolder, controller.refreshError, controller::refreshAfterVideoEditing)
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryTitleHeader(
    title: String,
    subtitle: String,
    reserveBackSpace: Boolean,
    horizontalPadding: Dp = 16.dp,
    selectionTitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .padding(start = horizontalPadding, end = horizontalPadding, top = 12.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (reserveBackSpace) {
            // 圆形按钮在悬浮层绘制；只保留水平空间，不改变两行标题的测量高度。
            Spacer(Modifier.width(TopPillHeight + 8.dp))
        }
        // 始终用普通标题和副标题占位，避免字体差异或编辑态切换让下方视频跳动。
        // 隐藏的占位内容不进入无障碍树；选中标题仍与右侧药丸对齐。
        Box(modifier = Modifier.weight(1f)) {
            Column(
                modifier = if (selectionTitle != null) {
                    Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { }
                } else Modifier,
            ) {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selectionTitle != null) {
                Text(
                    text = selectionTitle,
                    modifier = Modifier.padding(top = 8.dp),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun HeaderContent(
    selecting: Boolean,
    folderSelecting: Boolean,
    folderSelection: Set<Long>,
    onSelectAllFolders: () -> Unit,
    onExitFolderSelection: () -> Unit,
    folder: FolderItem?,
    tab: Int,
    controller: LibraryViewModel,
    onCreateFolder: () -> Unit,
    onOpenTrash: () -> Unit,
    viewMode: Int,
    onCycleView: () -> Unit,
    searchActive: Boolean,
    onSearchToggle: () -> Unit,
    onSettings: () -> Unit,
    onSelectAll: () -> Unit,
    onExitSelection: () -> Unit,
    onCloseFolder: () -> Unit,
    elevation: Float,
    hazeState: HazeState,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val menuMorph = rememberPillMenuMorphState()

    val inSelection = selecting || folderSelecting
    val allSelected = if (folderSelecting) {
        LibrarySelection.areAllSelected(folderSelection, controller.filteredFolderIds)
    } else {
        controller.allVideosSelected
    }

    // 只有操作按钮在药丸里；两种状态使用相同尺寸，切换编辑态时右上角不会跳动
    LibraryPillSurface(
        hazeState = hazeState,
        modifier = Modifier.width(TopPillWidth).height(TopPillHeight),
        shape = TopPillShape,
        shadowElevation = elevation.dp,
        morphState = menuMorph, morphExpanded = menuOpen,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (inSelection) {
                Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            } else {
                Arrangement.Start
            },
        ) {
            if (inSelection) {
                LibrarySelectionTools(
                    allSelected, if (folderSelecting) onSelectAllFolders else onSelectAll,
                    if (folderSelecting) onExitFolderSelection else onExitSelection,
                )
            } else {
                IconButton(onClick = onCycleView, modifier = Modifier.size(36.dp)) {
                    Icon(
                        painter = painterResource(viewIconRes(viewMode)),
                        contentDescription = "切换视图",
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onSearchToggle, modifier = Modifier.size(36.dp)) {
                    Icon(
                        painter = painterResource(
                            if (searchActive) R.drawable.ic_lucide_close else R.drawable.ic_lucide_search,
                        ),
                        contentDescription = "搜索",
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lucide_more),
                            contentDescription = "更多",
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    LibraryDropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        hazeState = hazeState,
                        morphState = menuMorph,
                    ) {
                        SortOption.entries.forEach { option ->
                            LibraryDropdownMenuItem(
                                pillStyle = true,
                                text = option.label,
                                selected = option == controller.sort,
                                onClick = {
                                    controller.updateSort(option)
                                    menuOpen = false
                                },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 6.dp),
                        ) {
                            Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) {
                                val dash = 4.dp.toPx()
                                val gap = 4.dp.toPx()
                                val color = Color.Black.copy(alpha = 0.16f)
                                var x = 0f
                                while (x < size.width) {
                                    drawLine(
                                        color = color,
                                        start = Offset(x, 0f),
                                        end = Offset((x + dash).coerceAtMost(size.width), 0f),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                    x += dash + gap
                                }
                            }
                        }
                        LibraryDropdownMenuItem(
                            pillStyle = true,
                            text = if (controller.showHidden) "不显示隐藏文件夹" else "显示隐藏文件夹",
                            onClick = {
                                controller.toggleShowHidden()
                                menuOpen = false
                            },
                        )
                        LibraryDropdownMenuItem(
                            pillStyle = true,
                            text = "新建文件夹",
                            onClick = { menuOpen = false; onCreateFolder() },
                        )
                        LibraryDropdownMenuItem(
                            pillStyle = true,
                            text = "回收站",
                            onClick = { menuOpen = false; onOpenTrash() },
                        )
                        LibraryDropdownMenuItem(
                            pillStyle = true,
                            text = "设置",
                            onClick = {
                                onSettings()
                                menuOpen = false
                            },
                        )
                    }
                }
            }
        }
    }
}

private data class PillEntry(
    val label: String,
    @DrawableRes val icon: Int? = null,
    val active: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
private fun PillEntries(
    entries: List<PillEntry>,
    modifier: Modifier = Modifier,
    width: Dp = 232.dp,
) {
    val activeIndex = entries.indexOfFirst { it.active }

    // 动画容器占满可用宽度；这一层放开最小约束，让药丸保留自己的宽度。
    Box(
        modifier = modifier.fillMaxWidth().height(56.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(modifier = Modifier.width(width).height(56.dp).padding(6.dp)) {
            val itemWidth = (maxWidth - 4.dp * (entries.size - 1)) / entries.size
            val targetOffset = if (activeIndex >= 0) itemWidth * activeIndex + 2.dp else 0.dp
            val indicatorOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                label = "pillIndicator",
            )

            if (activeIndex >= 0) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(indicatorOffset.roundToPx(), 0) }
                        .width(itemWidth)
                        .fillMaxHeight()
                        .clip(ContinuousRoundedShape(22.dp))
                        .background(LibraryPillSelectionColor),
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                entries.forEach { entry ->
                    val contentColor by animateGrayColor(Color.Black.copy(alpha = if (entry.enabled) 1f else 0.3f))
                    Box(
                        modifier = Modifier
                            .width(itemWidth)
                            .fillMaxHeight()
                            .clip(ContinuousRoundedShape(22.dp))
                            .clickable(
                                enabled = entry.enabled,
                                interactionSource = null,
                                indication = null,
                                role = Role.Button,
                                onClick = entry.onClick,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            entry.icon?.let { res ->
                                Icon(
                                    painter = painterResource(res),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = contentColor,
                                )
                            }
                            Text(
                                text = entry.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 15.sp,
                                color = contentColor,
                                fontWeight = if (entry.active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
internal fun SelectionCircle(
    selected: Boolean,
    modifier: Modifier = Modifier,
    subtle: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val selectedColor = if (subtle) LibraryPillSelectionColor else AccentGray
    val fillColor by animateGrayColor(
        if (selected) selectedColor else if (subtle) Color.Transparent else MaterialTheme.colorScheme.surface,
    )
    val borderColor by animateGrayColor(
        if (selected) selectedColor else if (subtle) Color.Black.copy(alpha = 0.35f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
    )
    val checkAlpha = animateFloatAsState(if (selected) 1f else 0f,
        tween(180, easing = FastOutSlowInEasing), label = "selectionCheck")
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(ContinuousPillShape)
            .background(fillColor)
            .border(
                width = 1.5.dp,
                color = borderColor,
                shape = ContinuousPillShape,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
                painter = painterResource(R.drawable.ic_lucide_check),
                contentDescription = null,
                tint = if (subtle) Color.Black else Color.White,
                modifier = Modifier.size(14.dp).graphicsLayer { alpha = checkAlpha.value },
            )
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    LibraryInputPill(active = active, modifier = modifier, input = { inputModifier ->
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            enabled = active,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = Color.Black,
            ),
            cursorBrush = SolidColor(Color.Black),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        text = "搜索视频名称",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.Black.copy(alpha = 0.7f),
                    )
                }
                inner()
            },
            modifier = inputModifier,
        )
    })
}

@Composable
private fun VideosPane(
    items: List<VideoItem>,
    repository: VideoRepository,
    selection: Set<Long>,
    selecting: Boolean,
    viewMode: Int,
    resumePositions: Map<Long, Long>,
    gridState: LazyGridState,
    listState: LazyListState,
    gridHeader: @Composable () -> Unit,
    listHeader: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onOpen: (VideoItem) -> Unit,
    onLongPress: (VideoItem) -> Unit,
) {
    if (items.isEmpty()) {
        MessageBlock(
            modifier = modifier.fillMaxSize(),
            text = "没有找到视频",
            action = null,
            onAction = {},
        )
    } else if (viewMode != 2) {
        VideoGrid(
            items = items,
            repository = repository,
            selection = selection,
            columns = if (viewMode == 1) 2 else 3,
            selectionMode = selecting,
            resumePositions = resumePositions,
            state = gridState,
            header = gridHeader,
            modifier = modifier,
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
            state = listState,
            header = listHeader,
            selectionMode = selecting,
            modifier = modifier,
            topPadding = 0.dp,
            bottomPadding = 118.dp,
            onClick = onOpen,
            onLongClick = onLongPress,
        )
    }
}

@Composable
private fun VideoList(
    items: List<VideoItem>,
    repository: VideoRepository,
    selection: Set<Long>,
    selectionMode: Boolean,
    state: LazyListState,
    header: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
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
        items(items, key = { it.id }) { item ->
            VideoListRow(
                item = item,
                repository = repository,
                selected = selection.contains(item.id),
                selectionMode = selectionMode,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoListRow(
    item: VideoItem,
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(50.dp)
                .clip(ContinuousRoundedShape(6.dp))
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
            if (selectionMode) {
                SelectionCircle(
                    selected = selected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp),
                )
            }
        }

        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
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
                .clip(ContinuousRoundedShape(18.dp))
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(ContinuousRoundedShape(8.dp))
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
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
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

@Composable
private fun MessageBlock(
    modifier: Modifier,
    text: String,
    action: String?,
    onAction: () -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
        if (action != null) {
            Button(onClick = onAction, modifier = Modifier.padding(top = 12.dp)) {
                Text(action)
            }
        }
    }
}

private fun shareVideos(context: Context, uris: List<Uri>) {
    if (uris.isEmpty()) return
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "video/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "分享"))
}

internal fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / 1024.0 / 1024.0 / 1024.0)
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    else -> "%.0f KB".format(bytes / 1024.0)
}
