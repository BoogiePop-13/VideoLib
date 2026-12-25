package com.local.videolib.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.local.videolib.R
import com.local.videolib.data.FolderItem
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.data.singleVideoForEditing
import com.local.videolib.player.PlayerActivity
import com.local.videolib.ui.components.ContinuousRoundedShape
import com.local.videolib.ui.components.EditPillAction
import com.local.videolib.ui.components.EditPillContent
import com.local.videolib.ui.components.EditPillHeight
import com.local.videolib.ui.components.EditPillWidth
import com.local.videolib.ui.components.GrayButton as Button
import com.local.videolib.ui.components.LibraryInputPill
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.components.LibraryTabPill
import com.local.videolib.ui.components.OneUiCollapsingPage
import com.local.videolib.ui.components.OneUiEmptyContent
import com.local.videolib.ui.components.OneUiLoadingIndicator
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs
import kotlinx.coroutines.launch

private const val ACCESS_NONE = 0
private const val ACCESS_PARTIAL = 1
private const val ACCESS_FULL = 2

@Composable
internal fun rememberLibraryPagerState(controller: LibraryViewModel): PagerState {
    val pager = rememberPagerState(initialPage = controller.initialLibraryTab) { 2 }
    LaunchedEffect(controller, pager) {
        snapshotFlow { pager.settledPage }.collect(controller::onLibraryTabSettled)
    }
    return pager
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoLibraryScreen() {
    val context = LocalContext.current
    val playerHost = LocalActivity.current ?: context

    val repository = remember { VideoRepository.getInstance(context.applicationContext) }

    val controller: LibraryViewModel = viewModel()
    val manager: MediaManagementViewModel = viewModel()
    val homeHaze = rememberHazeState()
    val folderHaze = rememberHazeState()
    val renaming = manager.dialog is ManagementDialog.RenameVideo || manager.dialog is ManagementDialog.RenameFolder

    // 三态权限：完全访问 / 仅选中项（Android 14+）/ 无权限
    fun currentAccess(): Int {
        val full = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VIDEO,
        ) == PackageManager.PERMISSION_GRANTED
        if (full) return ACCESS_FULL
        val partial = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        ) == PackageManager.PERMISSION_GRANTED
        return if (partial) ACCESS_PARTIAL else ACCESS_NONE
    }

    var access by remember { mutableIntStateOf(currentAccess()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = currentAccess()
        if (access != ACCESS_NONE) controller.load()
    }

    fun requestMediaAccess() {
        permissionLauncher.launch(arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
    }

    LaunchedEffect(Unit) {
        if (access == ACCESS_NONE) requestMediaAccess()
    }

    val pagerState = rememberLibraryPagerState(controller)
    val homeTitleExpanded = rememberSaveable { mutableStateOf(false) }
    val tab by remember(pagerState) { derivedStateOf { pagerState.currentPage } }
    val tabScope = rememberCoroutineScope()
    val viewMode = controller.viewMode
    val activeSearch = controller.searchFor(tab)
    val edit = controller.edit
    val scopedFolderSelection = edit.folderSelection
    val videoScroll = rememberLibraryScrollPosition()
    val folderScroll = rememberLibraryScrollPosition()
    val folderVideosScroll = rememberLibraryScrollPosition()
    var headerHeight by remember { mutableStateOf<IntState?>(null) }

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
    val folderVideos = if (folder != null) controller.visibleVideos else emptyList()
    val groupFolderVideosByDate = controller.groupFolderVideosByDate
    val folderDateGroups = remember(folderVideos, groupFolderVideosByDate) {
        if (groupFolderVideosByDate && folderVideos.isNotEmpty()) VideoDateGroups(folderVideos) else null
    }

    fun synchronizeViewPositions(previousMode: Int) {
        val nextMode = controller.viewMode
        if (previousMode == nextMode) return
        val titleBottom = headerHeight?.intValue ?: 0
        val inFolder = controller.currentFolder != null
        val videos = if (inFolder) controller.allVisibleVideos else controller.visibleVideos
        videoScroll.changeView(previousMode, nextMode, titleBottom, videos, idOf = VideoItem::uriString)
        folderScroll.changeView(previousMode, nextMode, titleBottom, controller.filteredFolders, idOf = FolderItem::id)
        if (inFolder) {
            folderVideosScroll.changeView(
                previousMode, nextMode, titleBottom, folderVideos, folderDateGroups?.videoIndices, VideoItem::uriString,
            )
        }
    }

    BackHandler(enabled = renaming || edit.videoSelecting || edit.folderSelecting || activeSearch.active || folder != null) {
        when {
            renaming -> manager.dialog = null
            edit.videoSelecting || edit.folderSelecting -> controller.clearSelection()
            activeSearch.active -> activeSearch.close()
            folder != null -> controller.closeFolder()
        }
    }

    // Re-entering the same folder after playback must retain its saved list/grid position.
    var scrollFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(folder?.id, controller.loading) {
        if (controller.loading) return@LaunchedEffect
        if (folder != null && folder.id != scrollFolderId) folderVideosScroll.reset()
        scrollFolderId = folder?.id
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
                val previousMode = controller.viewMode
                controller.syncSettingsFromPrefs()
                synchronizeViewPositions(previousMode)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.setLibraryActive(false)
        }
    }

    val pageCanvas = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surface
        else colorResource(R.color.library_light_canvas)
    val folderPage = folder?.let {
        val titleExpanded = rememberSaveable(it.id) { mutableStateOf(it.cover != null) }
        FolderPage(it.id, it.name, folderVideos, it.cover, folderDateGroups, titleExpanded)
    }
    LibraryFolderTransition(folderPage, pageCanvas) { page, active ->
        val inFolder = page != null
        val hazeState = if (inFolder) folderHaze else homeHaze
        val search = controller.searchFor(tab, inFolder)
        val selecting = active && edit.videoSelecting
        val folderSelecting = active && edit.folderSelecting
        val showSearch = search.active && !selecting && !folderSelecting
        val selectionTitle = when {
            folderSelecting -> "${scopedFolderSelection.size} 已选择"
            selecting -> "${selection.size} 已选择"
            else -> null
        }
        val pageTitle = page?.name ?: if (tab == 0) "视频" else "文件夹"
        val pageSubtitle = when {
            page != null -> "${page.videos.size} 个视频"
            tab == 0 -> "${controller.allVisibleCount} 个视频"
            else -> "${controller.filteredFolders.size} 个文件夹"
        }
        val pageScroll = when {
            inFolder -> folderVideosScroll
            tab == 0 -> videoScroll
            else -> folderScroll
        }
        val pageGrid = pageScroll.gridFor(viewMode)
        val hasContent = when {
            page != null -> page.videos.isNotEmpty()
            tab == 0 -> controller.allVisibleVideos.isNotEmpty()
            else -> controller.filteredFolders.isNotEmpty()
        }
        val scrollState = when {
            !hasContent || controller.loading || access == ACCESS_NONE -> null
            viewMode == 2 -> pageScroll.list
            else -> pageGrid
        }
        val browsingHome = active && !inFolder && selectionTitle == null && !search.active && manager.dialog == null
        val homeFade = rememberHomePillFade(if (browsingHome) scrollState else null)
        val expandedCover = page?.cover?.takeIf {
            access != ACCESS_NONE && !controller.loading && selectionTitle == null && !search.active
        }
        OneUiCollapsingPage(
            title = selectionTitle ?: pageTitle,
            subtitle = if (selectionTitle == null) pageSubtitle else "",
            pageKey = page?.id?.let { "folder:$it" } ?: "library",
            savedExpansion = page?.titleExpanded ?: homeTitleExpanded,
            hasExpandedCover = expandedCover != null,
            pinToolbarToTop = inFolder,
            titleOpacity = {
                // Only the two home tabs share a title that changes at the midpoint.
                if (!inFolder && selectionTitle == null) {
                    (1f - 2f * abs(pagerState.currentPageOffsetFraction)).coerceIn(0f, 1f)
                } else 1f
            },
            scrollOffset = {
                val index = if (viewMode == 2) pageScroll.list.firstVisibleItemIndex else pageGrid.firstVisibleItemIndex
                if (index > 0) Int.MAX_VALUE else if (viewMode == 2) {
                    pageScroll.list.firstVisibleItemScrollOffset
                } else pageGrid.firstVisibleItemScrollOffset
            },
            onBack = if (page != null && !selecting) ({
                if (controller.currentFolder?.id == page.id) controller.closeFolder()
            }) else null,
            hazeState = hazeState,
            modifier = Modifier.background(pageCanvas),
            edgeColor = pageCanvas,
            scrollState = scrollState,
            onScrollbarDrag = {
                pageScroll.clearRestoredAnchor()
                homeFade?.interrupt()
            },
            allowActionShadowOverflow = true,
            actions = { headerOverlap ->
                if (access != ACCESS_NONE && !controller.loading) {
                    Box(Modifier.homePillFade(homeFade)) {
                        LibraryToolbar(
                            controller = controller,
                            onCreateFolder = { manager.dialog = ManagementDialog.CreateFolder },
                            onOpenTrash = { TrashActivity.start(context) },
                            viewMode = viewMode,
                            onCycleView = {
                                val previousMode = controller.viewMode
                                controller.cycleViewMode()
                                synchronizeViewPositions(previousMode)
                            },
                            searchActive = search.active,
                            onSearchToggle = search::toggle,
                            onSettings = { context.startActivity(Intent(context, com.local.videolib.ui.settings.SettingsActivity::class.java)) },
                            hazeState = hazeState,
                            inFolder = inFolder,
                            headerOverlap = headerOverlap,
                        )
                    }
                }
            },
        ) { headerPadding, coverExpansion ->
            if (active) SideEffect { headerHeight = headerPadding }
            if (active && expandedCover != null) {
                FolderCoverStatusBar(LocalActivity.current?.window, coverExpansion)
            }
            val focusManager = LocalFocusManager.current
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(active, showSearch, renaming) {
                if (!active || (!showSearch && !renaming)) {
                    focusManager.clearFocus()
                    if (active) keyboard?.hide()
                }
            }
            Scaffold(
                modifier = Modifier.restoreHomePillsOnTouch(homeFade),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding).background(pageCanvas)) {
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
                        ) { OneUiLoadingIndicator() }

                        else -> {
                            val contentModifier = Modifier.fillMaxSize()
                            val manageAccess: (() -> Unit)? = if (access == ACCESS_PARTIAL) ::requestMediaAccess else null
                            val contentHeader: @Composable () -> Unit = { LibraryListHeader(headerPadding, manageAccess) }
                            if (page == null) {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .hazeSource(hazeState)
                                        // 页面底色参与采样，顶部和底部药丸自身不进入采样。
                                        .background(pageCanvas),
                                    userScrollEnabled = active && !selecting && !folderSelecting,
                                    beyondViewportPageCount = 1,
                                ) { currentTab ->
                                    val paneModifier = if (currentTab == tab && homeFade != null) {
                                        contentModifier.nestedScroll(homeFade)
                                    } else contentModifier
                                    if (currentTab == 0) {
                                        VideosPane(
                                            items = controller.allVisibleVideos,
                                            repository = repository,
                                            selection = selection,
                                            selecting = selecting,
                                            viewMode = viewMode,
                                            resumePositions = controller.resumePositions,
                                            scroll = videoScroll,
                                            active = active && pageScroll === videoScroll,
                                            header = contentHeader,
                                            manageAccess = manageAccess,
                                            modifier = paneModifier,
                                            onOpen = { item -> if (selecting) controller.toggle(item) else PlayerActivity.start(playerHost, item) },
                                            onLongPress = controller::toggle,
                                        )
                                    } else {
                                        val folders = controller.filteredFolders
                                        if (folders.isEmpty()) {
                                            MessageBlock(
                                                modifier = Modifier.fillMaxSize(),
                                                text = "没有找到文件夹",
                                                action = manageAccess?.let { "管理视频权限" },
                                                onAction = manageAccess ?: {},
                                            )
                                        } else {
                                            FoldersPane(
                                                folders = folders,
                                                repository = repository,
                                                selectionMode = folderSelecting,
                                                selectedIds = scopedFolderSelection,
                                                hiddenIds = controller.hiddenIds,
                                                viewMode = viewMode,
                                                scroll = folderScroll,
                                                active = active && pageScroll === folderScroll,
                                                header = contentHeader,
                                                modifier = paneModifier,
                                                onOpen = { f -> if (folderSelecting) edit.toggleFolder(f.id) else controller.openFolder(f) },
                                                onLongPress = { edit.startFolder(it.id) },
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier.fillMaxSize().hazeSource(hazeState),
                                    color = pageCanvas,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ) {
                                    Box(Modifier.fillMaxSize()) {
                                        if (expandedCover != null) {
                                            val bitmap by rememberVideoThumbnail(repository, expandedCover, 720)
                                            FolderExpandedCover(
                                                bitmap, pageTitle, pageSubtitle, headerPadding, coverExpansion,
                                            )
                                        }
                                        VideosPane(
                                            items = page.videos,
                                            repository = repository,
                                            selection = selection,
                                            selecting = selecting,
                                            viewMode = viewMode,
                                            resumePositions = controller.resumePositions,
                                            scroll = folderVideosScroll,
                                            active = active,
                                            header = contentHeader,
                                            manageAccess = manageAccess,
                                            modifier = contentModifier,
                                            dateGroups = page.dateGroups,
                                            onOpen = { item -> if (selecting) controller.toggle(item) else PlayerActivity.start(playerHost, item) },
                                            onLongPress = controller::toggle,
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
                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
                                    .homePillFade(homeFade),
                            ) {
                                val pillMode = when {
                                    renaming -> "rename"
                                    folderSelecting -> "folder"
                                    selecting -> "selection"
                                    showSearch -> "search"
                                    inFolder -> "none"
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
                                val pillTransition = updateTransition(pillMode, label = "bottomPill")
                                val pillOpacity by pillTransition.animateFloat(
                                    transitionSpec = {
                                        tween(if (targetState == "none") 140 else 200)
                                    },
                                    label = "bottomPillOpacity",
                                ) { if (it == "none") 0f else 1f }
                                val pillHeight by animateDpAsState(
                                    targetValue = if (pillMode == "folder" || pillMode == "selection") EditPillHeight else 56.dp,
                                    animationSpec = tween(240), label = "bottomPillHeight",
                                )
                                // Remove the fully hidden surface so it cannot block the videos underneath.
                                if (pillOpacity > 0f || pillMode != "none") {
                                    LibraryPillSurface(
                                        hazeState = hazeState,
                                        shape = ContinuousRoundedShape(pillHeight / 2),
                                        modifier = Modifier.align(Alignment.Center).width(pillWidth).height(pillHeight),
                                        opacity = pillOpacity,
                                    ) { }
                                }
                                pillTransition.AnimatedContent(
                                    transitionSpec = {
                                        ((fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 6 }) togetherWith
                                            (fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 6 }))
                                            .using(SizeTransform(clip = false))
                                    },
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxWidth().height(84.dp),
                                ) { mode ->
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        when (mode) {
                                            "rename" -> RenamePill(manager, active = active && renaming)
                                            "search" -> SearchBar(
                                                query = search.query,
                                                folders = tab == 1 && !inFolder,
                                                onQueryChange = search::update,
                                                active = active && showSearch,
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
                                                            controller.setFoldersHidden(selectedFolders, !allHidden)
                                                            edit.clear()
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
                                                EditPillContent(actions = entries) { top ->
                                                    MediaManagementMenu(manager, hazeState, top, active = active && mode == pillMode)
                                                }
                                            }

                                            "selection" -> EditPillContent(
                                                actions = listOf(
                                                    EditPillAction("分享", R.drawable.ic_lucide_share, enabled = selection.isNotEmpty()) {
                                                        shareVideos(context, controller.selectedVideos())
                                                    },
                                                    EditPillAction("编辑", R.drawable.ic_lucide_pencil, enabled = editTarget != null && !editorOpening, loading = editorOpening) {
                                                        editSelectedVideo()
                                                    },
                                                    EditPillAction("删除", R.drawable.ic_lucide_trash, enabled = selection.isNotEmpty()) {
                                                        manager.request(SystemMediaAction.TRASH, controller.selectedVideos())
                                                    },
                                                    EditPillAction("更多", R.drawable.ic_lucide_more, enabled = selection.isNotEmpty()) {
                                                        manager.dialog = ManagementDialog.VideoMenu(controller.selectedVideos())
                                                    },
                                                ),
                                            ) { top ->
                                                MediaManagementMenu(manager, hazeState, top, active = active && mode == pillMode)
                                            }

                                            "tabs" -> LibraryTabPill(pagerState, enabled = active && pillMode == "tabs", onSelect = { target ->
                                                tabScope.launch {
                                                    pagerState.animateScrollToPage(target, animationSpec = LibraryTabSwitchSpec)
                                                }
                                            })
                                            else -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    MediaManagementDialogs(manager, if (folder == null) homeHaze else folderHaze, controller.folders,
        folder, controller.refreshError, controller::refreshAfterVideoEditing)
}

@Composable
private fun SearchBar(
    query: String,
    folders: Boolean,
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
                        text = if (folders) "搜索文件夹名称" else "搜索视频名称",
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
internal fun MessageBlock(
    modifier: Modifier,
    text: String,
    action: String?,
    onAction: () -> Unit,
) {
    OneUiEmptyContent(modifier) {
        Column(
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
}

internal fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / 1024.0 / 1024.0 / 1024.0)
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    else -> "%.0f KB".format(bytes / 1024.0)
}



