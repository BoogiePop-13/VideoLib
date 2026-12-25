package com.local.videolib.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.local.videolib.data.FolderItem
import com.local.videolib.data.ForegroundRefreshGate
import com.local.videolib.data.HiddenFolderStore
import com.local.videolib.data.LibraryProjection
import com.local.videolib.data.LibraryProjectionBuilder
import com.local.videolib.data.LibraryProjectionInput
import com.local.videolib.data.LibrarySelection
import com.local.videolib.data.SortOption
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.data.ManagedFolder
import com.local.videolib.data.ManagedFolderStore
import com.local.videolib.data.migratePlaybackHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 媒体库状态。放在 ViewModel 里：旋转屏幕、返回重进都不会重新扫描媒体库；
 * 排序方式和搜索词用 SavedStateHandle 持久化，进程被杀后也能恢复。
 */
class LibraryViewModel(
    application: Application,
    private val state: SavedStateHandle,
) : AndroidViewModel(application) {

    private val repository = VideoRepository.getInstance(application)
    private val hiddenStore = HiddenFolderStore(application)
    private val prefs = com.local.videolib.data.PrefsStore(application)
    private val progress = ResumePositionIndex(prefs)
    private val folderStore = ManagedFolderStore(application)
    private class LibraryRecords(val videos: List<VideoItem>, val folders: List<ManagedFolder>)
    private var sourceRecords by mutableStateOf<LibraryRecords?>(null, referentialEqualityPolicy())
    private var projection by mutableStateOf(LibraryProjection(), referentialEqualityPolicy())
    private val projectionBuilder = LibraryProjectionBuilder()
    private var loadedOnce = false
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)
    private val refreshGate = ForegroundRefreshGate()
    var refreshError by mutableStateOf<String?>(null)
        private set
    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { enqueueRefresh(fromObserver = true) }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun observeLibrary() {
        getApplication<Application>().contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, mediaObserver,
        )
        viewModelScope.launch {
            // Finish each read; changes arriving during it stay queued for the next pass.
            refreshRequests.receiveAsFlow().debounce { refreshGate.debounceMillis }.collect {
                if (!refreshGate.takePending()) return@collect
                try {
                    if (!loadedOnce) loading = true
                    val seed = progress.needsSeed
                    val (records, positions) = withContext(Dispatchers.IO) {
                        val app = getApplication<Application>()
                        val videos = repository.loadVideos()
                        migratePlaybackHistory(app, videos,
                            app.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED)
                        LibraryRecords(videos, folderStore.load()) to if (seed) prefs.allResumePositions() else null
                    }
                    if (!refreshGate.isActive) {
                        refreshGate.request()
                        return@collect
                    }
                    hiddenIds = hiddenStore.load()
                    sourceRecords = records
                    positions?.let(progress::seed)
                    refreshError = null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    refreshGate.request()
                    if (refreshGate.isActive) refreshError = "无法刷新媒体库，请检查视频访问权限后重试"
                    loading = false
                }
            }
        }
    }

    private fun projectionInput(): LibraryProjectionInput? = sourceRecords?.let { records ->
        LibraryProjectionInput(
            records.videos, records.folders, showHidden, hiddenIds, videoSearch.query, sort,
            folderSearch.query, insideSearch.query, openFolderId,
        )
    }

    private fun observeProjection() {
        viewModelScope.launch {
            snapshotFlow { projectionInput() }.filterNotNull().collectLatest { input ->
                val updated = withContext(Dispatchers.Default) { projectionBuilder.build(input) }
                // A keystroke or refresh may arrive before the background result is delivered.
                if (input != projectionInput()) return@collectLatest
                applyProjection(updated)
            }
        }
    }

    internal fun applyProjection(updated: LibraryProjection) {
        projection = updated
        if (openFolderId != null && currentFolder == null) closeFolder()
        edit.retainAvailable(filteredVideoIds, filteredFolderIds)
        loadedOnce = true
        loading = false
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(mediaObserver)
        progress.close()
    }

    val videos: List<VideoItem> get() = projection.videos

    var loading by mutableStateOf(true)
        private set

    var sort by mutableStateOf(
        runCatching {
            SortOption.valueOf(state.get<String>(KEY_SORT) ?: prefs.sortName)
        }.getOrDefault(SortOption.DATE_DESC),
    )
        private set

    internal var groupFolderVideosByDate by mutableStateOf(prefs.groupFolderVideosByDate)
        private set

    internal fun setFolderDateGrouping(enabled: Boolean) {
        groupFolderVideosByDate = enabled
        prefs.groupFolderVideosByDate = enabled
    }

    private val videoSearch = LibrarySearch(state, "video_query")
    private val folderSearch = LibrarySearch(state, "folder_query")
    private val insideSearch = LibrarySearch(state, "inside_query")

    // Both pages are drawn during navigation. Each keeps its own query until it leaves.
    internal fun searchFor(tab: Int, inFolder: Boolean = currentFolder != null): LibrarySearch = when {
        inFolder -> insideSearch
        tab == 1 -> folderSearch
        else -> videoSearch
    }

    internal val edit = LibraryEditSession()
    val selection: Set<String> get() = edit.videos

    private var openFolderId by mutableStateOf(state.get<Long>(KEY_FOLDER))
    val currentFolder: FolderItem? get() = openFolderId?.let(projection.foldersById::get)

    // An existing Android task can still restore its open folder through SavedStateHandle.
    internal val initialLibraryTab = if (openFolderId != null) 1 else prefs.lastLibraryTab

    internal fun onLibraryTabSettled(tab: Int) {
        prefs.lastLibraryTab = if (openFolderId != null) 1 else tab
    }

    var hiddenIds by mutableStateOf(hiddenStore.load())
        private set

    var showHidden by mutableStateOf(prefs.showHiddenFolders)
        private set

    /** 视图模式：0 三列 / 1 两列 / 2 列表（持久化，重启后保持） */
    var viewMode by mutableIntStateOf(prefs.viewMode)
        private set

    fun cycleViewMode() {
        viewMode = (viewMode + 1) % 3
        prefs.viewMode = viewMode
    }

    /** 播放进度：网格上显示"继续播放"进度条 */
    val resumePositions: Map<String, Long> get() = progress.values

    /** 从设置页返回时同步显示相关设置（视图模式 / 排序 / 显示隐藏文件夹） */
    fun syncSettingsFromPrefs() {
        viewMode = prefs.viewMode
        val savedSort = runCatching { SortOption.valueOf(prefs.sortName) }.getOrNull()
        if (savedSort != null && savedSort != sort) {
            sort = savedSort
            state[KEY_SORT] = savedSort.name
        }
        if (showHidden != prefs.showHiddenFolders) {
            showHidden = prefs.showHiddenFolders
        }
    }

    fun clearThumbnailCache(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearThumbnailCache()
            onDone()
        }
    }

    val folders: List<FolderItem> get() = projection.folders
    val filteredFolders: List<FolderItem> get() = projection.filteredFolders
    val filteredFolderIds: Set<Long> get() = projection.filteredFolderIds

    private val allFilteredVideos: List<VideoItem> get() = projection.allFilteredVideos
    val filteredVideos: List<VideoItem> get() = currentFolder?.let {
        projection.filteredByFolder[it.id].orEmpty()
    } ?: allFilteredVideos
    private val filteredVideoIds: Set<String> get() = currentFolder?.let {
        projection.filteredIdsByFolder[it.id].orEmpty()
    } ?: projection.filteredVideoIds

    val allVideosSelected: Boolean
        get() = LibrarySelection.areAllSelected(selection, filteredVideoIds)

    // Expose the full range to the scrollbar. Lazy layouts still load individual cells on demand.
    val visibleVideos: List<VideoItem> get() = filteredVideos

    /** 全部视频数量（忽略当前文件夹），供底层页面标题使用 */
    val allVisibleCount: Int
        get() = allFilteredVideos.size

    /** 忽略当前文件夹的全部视频，文件夹页滑入时作为底层内容 */
    val allVisibleVideos: List<VideoItem> get() = allFilteredVideos

    val totalVisibleCount: Int
        get() = filteredVideos.size

    fun isHidden(folder: FolderItem): Boolean = folder.id in hiddenIds

    fun load() = enqueueRefresh(fromObserver = false)

    private fun enqueueRefresh(fromObserver: Boolean) {
        if (refreshGate.request(fromObserver)) refreshRequests.trySend(Unit)
    }

    fun setLibraryActive(active: Boolean) {
        if (refreshGate.setActive(active)) refreshRequests.trySend(Unit)
    }

    fun refreshThumbnailCache() {
        viewModelScope.launch { repository.trimDiskCache() }
    }

    fun refreshAfterVideoEditing() {
        load()
    }

    fun updateSort(option: SortOption) {
        sort = option
        state[KEY_SORT] = option.name
        prefs.sortName = option.name
    }

    fun openFolder(folder: FolderItem) {
        if (folder.id !in projection.foldersById) return
        insideSearch.close()
        openFolderId = folder.id
        state[KEY_FOLDER] = folder.id
        prefs.lastLibraryTab = 1
        clearSelection()
    }

    fun closeFolder() {
        openFolderId = null
        state.remove<Long>(KEY_FOLDER)
        insideSearch.close()
        clearSelection()
    }

    fun toggle(item: VideoItem) {
        val key = item.uriString
        if (key !in filteredVideoIds) return
        edit.toggleVideo(key)
    }

    fun clearSelection() {
        edit.clear()
    }

    fun toggleSelectAll() {
        edit.toggleAllVideos(filteredVideoIds)
    }

    fun selectedVideos(): List<VideoItem> =
        filteredVideos.filter { it.uriString in selection }.distinctBy { it.uriString }
            .takeIf { it.size == selection.size }.orEmpty()

    fun urisInFolder(folderId: Long): List<Uri> =
        projection.videosByFolder[folderId].orEmpty().map { it.uri }

    fun onDeleted() {
        clearSelection()
        load()
    }

    fun toggleShowHidden() {
        showHidden = !showHidden
        prefs.showHiddenFolders = showHidden
    }

    fun setFoldersHidden(folders: List<FolderItem>, hidden: Boolean) {
        val ids = folders.mapTo(HashSet()) { it.id }
        if (ids.isEmpty()) return
        hiddenIds = hiddenStore.update { if (hidden) it + ids else it - ids }
        if (hidden && openFolderId in ids) closeFolder()
    }

    // Start only after every Compose state read by snapshotFlow has been initialized.
    init {
        observeLibrary()
        observeProjection()
    }

    private companion object {
        const val KEY_SORT = "sort"
        const val KEY_FOLDER = "open_folder_id"
    }
}
