package com.local.videolib.ui

import android.app.Application
import android.net.Uri
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
        override fun onChange(selfChange: Boolean) { load() }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun observeLibrary() {
        getApplication<Application>().contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, mediaObserver,
        )
        viewModelScope.launch {
            // Finish each read; changes arriving during it stay queued for the next pass.
            refreshRequests.receiveAsFlow().debounce(300).collect {
                if (!refreshGate.takePending()) return@collect
                try {
                    if (!loadedOnce) loading = true
                    val (records, positions) = withContext(Dispatchers.IO) {
                        LibraryRecords(repository.loadVideos(), folderStore.load()) to prefs.allResumePositions()
                    }
                    if (!refreshGate.isActive) {
                        refreshGate.request()
                        return@collect
                    }
                    sourceRecords = records
                    resumePositions = positions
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
        LibraryProjectionInput(records.videos, records.folders, showHidden, hiddenIds, query, sort)
    }

    private fun observeProjection() {
        viewModelScope.launch {
            snapshotFlow { projectionInput() }.filterNotNull().collectLatest { input ->
                val updated = withContext(Dispatchers.Default) { projectionBuilder.build(input) }
                // A keystroke or refresh may arrive before the background result is delivered.
                if (input != projectionInput()) return@collectLatest
                projection = updated
                currentFolder = currentFolder?.let { updated.foldersById[it.id] }
                selection = selection.intersect(filteredVideoIds)
                loadedOnce = true
                loading = false
            }
        }
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(mediaObserver)
        super.onCleared()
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

    var query by mutableStateOf(state.get<String>(KEY_QUERY) ?: "")
        private set

    var selection by mutableStateOf<Set<Long>>(emptySet())
        private set

    var currentFolder by mutableStateOf<FolderItem?>(null)
        private set

    var hiddenIds by mutableStateOf(hiddenStore.load())
        private set

    var showHidden by mutableStateOf(prefs.showHiddenFolders)
        private set

    /** 视图模式：0 三列 / 1 两列 / 2 列表（持久化，重启后保持） */
    var viewMode by mutableStateOf(prefs.viewMode)
        private set

    fun cycleViewMode() {
        viewMode = (viewMode + 1) % 3
        prefs.viewMode = viewMode
    }

    /** 播放进度：网格上显示"继续播放"进度条 */
    var resumePositions by mutableStateOf<Map<Long, Long>>(emptyMap())
        private set

    /** 从设置页返回时同步显示相关设置（视图模式 / 排序 / 显示隐藏文件夹） */
    fun syncSettingsFromPrefs() {
        viewMode = prefs.viewMode
        val savedSort = runCatching { SortOption.valueOf(prefs.sortName) }.getOrNull()
        if (savedSort != null && savedSort != sort) {
            sort = savedSort
            state[KEY_SORT] = savedSort.name
            resetPaging()
        }
        if (showHidden != prefs.showHiddenFolders) {
            showHidden = prefs.showHiddenFolders
            resetPaging()
        }
    }

    fun refreshResumePositions() {
        resumePositions = prefs.allResumePositions()
    }

    fun resetResumePositions() {
        prefs.clearAllResumePositions()
        resumePositions = emptyMap()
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

    /** 分页窗口：大库时只组合前 N 个，滚动到底再追加，避免一次性测量上千项 */
    var pageSize by mutableStateOf(PAGE_STEP)
        private set

    private val allFilteredVideos: List<VideoItem> get() = projection.allFilteredVideos
    val filteredVideos: List<VideoItem> get() = currentFolder?.let {
        projection.filteredByFolder[it.id].orEmpty()
    } ?: allFilteredVideos
    private val filteredVideoIds: Set<Long> get() = currentFolder?.let {
        projection.filteredIdsByFolder[it.id].orEmpty()
    } ?: projection.filteredVideoIds

    val allVideosSelected: Boolean
        get() = LibrarySelection.areAllSelected(selection, filteredVideoIds)

    val visibleVideos: List<VideoItem> by derivedStateOf {
        filteredVideos.take(pageSize)
    }

    /** 全部视频数量（忽略当前文件夹），供底层页面标题使用 */
    val allVisibleCount: Int
        get() = allFilteredVideos.size

    /** 忽略当前文件夹的全部视频，文件夹页滑入时作为底层内容 */
    val allVisibleVideos: List<VideoItem> by derivedStateOf {
        allFilteredVideos.take(pageSize)
    }

    val totalVisibleCount: Int
        get() = filteredVideos.size

    fun loadMore() {
        if (pageSize < filteredVideos.size) pageSize += PAGE_STEP
    }

    fun resetPaging() {
        pageSize = PAGE_STEP
    }

    fun isHidden(folder: FolderItem): Boolean = folder.id in hiddenIds

    fun load() {
        if (refreshGate.request()) refreshRequests.trySend(Unit)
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
        resetPaging()
    }

    fun updateQuery(value: String) {
        query = value
        state[KEY_QUERY] = value
        resetPaging()
    }

    fun openFolder(folder: FolderItem) {
        currentFolder = folder
        clearSelection()
        resetPaging()
    }

    fun closeFolder() {
        currentFolder = null
        clearSelection()
        resetPaging()
    }

    fun toggle(item: VideoItem) {
        selection = if (selection.contains(item.id)) selection - item.id else selection + item.id
    }

    fun clearSelection() {
        selection = emptySet()
    }

    fun toggleSelectAll() {
        selection = LibrarySelection.toggleAll(selection, filteredVideoIds)
    }

    fun selectedUris(): List<Uri> =
        filteredVideos.filter { selection.contains(it.id) }.map { it.uri }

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

    fun hideFolder(folder: FolderItem) {
        hiddenIds = hiddenIds + folder.id
        hiddenStore.save(hiddenIds)
        if (currentFolder?.id == folder.id) currentFolder = null
    }

    fun unhideFolder(folder: FolderItem) {
        hiddenIds = hiddenIds - folder.id
        hiddenStore.save(hiddenIds)
    }

    // Start only after every Compose state read by snapshotFlow has been initialized.
    init {
        observeLibrary()
        observeProjection()
    }

    private companion object {
        const val KEY_SORT = "sort"
        const val KEY_QUERY = "query"
        const val PAGE_STEP = 120
    }
}
