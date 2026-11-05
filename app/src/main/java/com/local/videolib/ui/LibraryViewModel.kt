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
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.local.videolib.data.FolderItem
import com.local.videolib.data.HiddenFolderStore
import com.local.videolib.data.LibraryLogic
import com.local.videolib.data.LibrarySelection
import com.local.videolib.data.SortOption
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository
import com.local.videolib.data.ManagedFolder
import com.local.videolib.data.ManagedFolderStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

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
    private var managedFolders by mutableStateOf<List<ManagedFolder>>(emptyList())
    private var loadedOnce = false
    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    var refreshError by mutableStateOf<String?>(null)
        private set
    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { refreshRequests.tryEmit(Unit) }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun observeLibrary() {
        getApplication<Application>().contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, mediaObserver,
        )
        viewModelScope.launch {
            refreshRequests.debounce(300).collectLatest {
                try {
                    if (!loadedOnce) loading = true
                    val records = folderStore.load()
                    val updated = LibraryLogic.withManagedFolders(repository.loadVideos(), records)
                    managedFolders = records
                    videos = updated
                    currentFolder?.let { previous ->
                        currentFolder = folders.firstOrNull { it.id == previous.id }
                    }
                    selection = selection.intersect(filteredVideos.mapTo(HashSet()) { it.id })
                    resumePositions = prefs.allResumePositions()
                    loadedOnce = true
                    refreshError = null
                    repository.trimDiskCache()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    refreshError = "无法刷新媒体库，请检查视频访问权限后重试"
                } finally {
                    loading = false
                }
            }
        }
    }

    init { observeLibrary() }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(mediaObserver)
        super.onCleared()
    }

    var videos by mutableStateOf<List<VideoItem>>(emptyList())
        private set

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

    val folders: List<FolderItem> by derivedStateOf {
        LibraryLogic.folders(videos, showHidden, hiddenIds, managedFolders)
    }

    val filteredFolders: List<FolderItem> by derivedStateOf {
        LibraryLogic.foldersMatching(folders, query)
    }

    val filteredFolderIds: Set<Long> by derivedStateOf {
        filteredFolders.map { it.id }.toSet()
    }

    /** 分页窗口：大库时只组合前 N 个，滚动到底再追加，避免一次性测量上千项 */
    var pageSize by mutableStateOf(PAGE_STEP)
        private set

    // 派生状态复用筛选/排序结果；计数和分页不再各自执行全量排序。
    // https://developer.android.com/develop/ui/compose/performance/bestpractices#use-derivedstateof
    private val allFilteredVideos: List<VideoItem> by derivedStateOf {
        LibraryLogic.filterAndSort(
            videos = videos,
            folderId = null,
            showHidden = showHidden,
            hiddenIds = hiddenIds,
            query = query,
            option = sort,
        )
    }

    val filteredVideos: List<VideoItem> by derivedStateOf {
        val folderId = currentFolder?.id
        if (folderId == null) allFilteredVideos else allFilteredVideos.filter { it.bucketId == folderId }
    }

    private val filteredVideoIds: Set<Long> by derivedStateOf {
        filteredVideos.map { it.id }.toSet()
    }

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
        refreshRequests.tryEmit(Unit)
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
        videos.filter { it.bucketId == folderId }.map { it.uri }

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

    private companion object {
        const val KEY_SORT = "sort"
        const val KEY_QUERY = "query"
        const val PAGE_STEP = 120
    }
}
