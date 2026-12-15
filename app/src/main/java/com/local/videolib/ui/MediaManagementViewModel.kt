package com.local.videolib.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.local.videolib.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable

sealed interface ManagementDialog {
    data class VideoMenu(val videos: List<VideoItem>) : ManagementDialog
    data class FolderMenu(val folders: List<FolderItem>, val videos: List<VideoItem>) : ManagementDialog
    data class RenameVideo(val video: VideoItem) : ManagementDialog
    data class VideoDetails(val video: VideoItem) : ManagementDialog
    data class RenameFolder(val folder: FolderItem, val videos: List<VideoItem>) : ManagementDialog
    data object CreateFolder : ManagementDialog
    data class Transfer(val videos: List<VideoItem>, val folders: List<FolderItem>, val copy: Boolean) : ManagementDialog
    data class RemoveFolders(val folders: List<FolderItem>, val videos: List<VideoItem>) : ManagementDialog
    data class TrashConfirmation(val action: SystemMediaAction, val videos: List<VideoItem>) : ManagementDialog
}

enum class SystemMediaAction { WRITE, TRASH, RESTORE, DELETE }

private data class TransferFolder(val source: FolderItem, val volume: String, val path: String, val wasEmpty: Boolean)
private data class TransferPlan(val entries: List<TransferEntry>, val folders: List<TransferFolder>, val copy: Boolean)

class SystemMediaRequest(
    val action: SystemMediaAction,
    val videos: List<VideoItem>,
    val folders: List<FolderItem> = emptyList(),
    val onWritten: (suspend () -> Unit)? = null,
) {
    var batchIndex = 0
    var launched = false
    val batches = videos.distinctBy { it.uriString }.chunked(2000)
}

class MediaManagementViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VideoRepository.getInstance(application)
    private val store = ManagedFolderStore(application)
    private val files = MediaFileManager(application)
    private var operationJob: Job? = null
    private var transferPlan: TransferPlan? = null
    var transferTask by mutableStateOf<TransferBatch?>(null)
        private set
    var transferReport by mutableStateOf<TransferReport?>(null)
        private set
    var dialog by mutableStateOf<ManagementDialog?>(null)
    var systemRequest by mutableStateOf<SystemMediaRequest?>(null)
        private set
    var requestRevision by mutableIntStateOf(0)
        private set
    var busy by mutableStateOf(false)
        private set
    var progress by mutableStateOf("")
        private set
    var message by mutableStateOf<String?>(null)
    var libraryRevision by mutableIntStateOf(0)
        private set
    private var observingTrash = false
    var trash by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var trashLoading by mutableStateOf(false)
        private set

    fun observeTrash() { observingTrash = true; refreshTrash() }
    fun refreshTrash() {
        viewModelScope.launch {
            trashLoading = true
            try { trash = repository.loadVideos(trashed = true) }
            catch (_: SecurityException) { message = "无法读取回收站，请检查视频访问权限" }
            catch (_: Exception) { message = "无法读取系统回收站，请重试" }
            finally { trashLoading = false }
        }
    }

    fun request(action: SystemMediaAction, videos: List<VideoItem>, folders: List<FolderItem> = emptyList(), onWritten: (suspend () -> Unit)? = null) {
        if (busy || systemRequest != null) return
        dialog = null
        if (videos.isEmpty()) {
            runOperation { store.remove(folders.mapTo(HashSet()) { it.id }); message = "已移除空文件夹记录" }
        } else {
            systemRequest = SystemMediaRequest(action, videos, folders, onWritten)
            requestRevision++
        }
    }

    fun systemResult(approved: Boolean) {
        val request = systemRequest ?: return
        if (!approved) {
            systemRequest = null
            message = when {
                request.batchIndex == 0 -> "已取消操作"
                request.action == SystemMediaAction.WRITE -> "已取消授权，未更改视频"
                else -> "已停止后续操作，之前确认的项目已处理"
            }
            libraryRevision++
            if (observingTrash) refreshTrash()
            return
        }
        request.batchIndex++
        if (request.batchIndex < request.batches.size) {
            request.launched = false
            requestRevision++
            return
        }
        systemRequest = null
        runOperation {
            if (request.action == SystemMediaAction.WRITE) {
                request.onWritten?.invoke()
            } else {
                if (request.action == SystemMediaAction.TRASH && request.folders.isNotEmpty()) {
                    val remaining = repository.loadVideos()
                    val empty = request.folders.filter { folder -> remaining.none {
                        it.volumeName == folder.volumeName && it.relativePath.equals(folder.relativePath, true)
                    } }
                    store.remove(empty.mapTo(HashSet()) { it.id })
                }
                message = when (request.action) {
                    SystemMediaAction.TRASH -> "已移入回收站"
                    SystemMediaAction.RESTORE -> "已恢复视频"
                    else -> "已永久删除"
                }
            }
        }
    }

    fun systemLaunchFailed() {
        systemRequest = null
        message = "无法发起系统确认，请刷新媒体库后重试"
    }

    private fun runOperation(block: suspend () -> Unit) {
        dialog = null
        progress = ""
        message = null
        transferTask = null
        transferReport = null
        busy = true
        operationJob = viewModelScope.launch {
            try { withContext(Dispatchers.IO) { block() } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: IllegalArgumentException) { message = error.message ?: "名称或目标目录无效" }
            catch (_: SecurityException) { message = "无法访问视频，请重新授权后重试" }
            catch (_: Exception) { message = "操作未完成，请检查目标目录、剩余空间和视频是否仍存在" }
            finally {
                busy = false
                transferTask?.let { task -> task.report?.let { result ->
                    transferReport = result.takeIf { it.cancelled || it.retryEntries.isNotEmpty() }
                    if (transferReport == null && message == null) message = "${if (task.copy) "复制" else "移动"}完成：${result.completed.size} 个视频"
                } }
                libraryRevision++
                if (observingTrash) refreshTrash()
            }
        }
    }

    fun cancelTransfer() {
        transferTask?.takeIf { it.progress.value.running }?.let {
            it.requestCancellation()
            operationJob?.cancel()
        }
    }

    fun dismissTransferReport() { transferReport = null }

    fun retryTransfer() {
        val plan = transferPlan ?: return
        val entries = transferReport?.retryEntries?.takeIf { it.isNotEmpty() } ?: return
        val operation: suspend () -> Unit = { executeTransfer(plan.copy(entries = entries)) }
        transferReport = null
        if (plan.copy) runOperation(operation)
        else request(SystemMediaAction.WRITE, entries.map { it.video }, onWritten = operation)
    }

    fun createFolder(volume: String, parent: String, name: String) = runOperation {
        val path = MediaPaths.child(parent, name)
        val videos = repository.loadVideos()
        require(videos.none { it.volumeName == volume && it.relativePath.equals(path, true) } &&
            store.load().none { it.volumeName == volume && it.relativePath.equals(path, true) }) { "已有同名文件夹" }
        store.add(volume, path, videos.mapTo(HashSet()) { it.bucketId })
        message = "已新建文件夹"
    }

    fun renameVideo(video: VideoItem, name: String) {
        val validated = runCatching { MediaPaths.videoName(name, video.name) }
            .getOrElse { message = it.message; return }
        if (validated == video.name) { dialog = null; return }
        request(SystemMediaAction.WRITE, listOf(video)) {
            files.change(VideoChange(video, validated, video.relativePath))
            message = "已重命名"
        }
    }

    fun renameFolder(folder: FolderItem, videos: List<VideoItem>, name: String) {
        val path = runCatching { MediaPaths.child(folder.relativePath.trimEnd('/').substringBeforeLast('/', "") + "/", name) }
            .getOrElse { message = it.message; return }
        if (path == folder.relativePath) { dialog = null; return }
        val operation: suspend () -> Unit = {
            val all = repository.loadVideos()
            require(all.none { it.volumeName == folder.volumeName && it.relativePath.equals(path, true) } &&
                store.load().none { it.volumeName == folder.volumeName && it.relativePath.equals(path, true) }) { "已有同名文件夹" }
            transferItems(videos, listOf(folder), folder.volumeName, path, copy = false, exactFolderPath = true)
        }
        if (videos.isEmpty()) runOperation(operation) else request(SystemMediaAction.WRITE, videos, onWritten = operation)
    }

    fun transfer(videos: List<VideoItem>, folders: List<FolderItem>, volume: String, path: String, copy: Boolean) {
        val normalized = runCatching { MediaPaths.path(path) }.getOrElse { message = it.message; return }
        if (!copy && videos.any { it.volumeName != volume }) { message = "移动暂不支持跨存储设备，请先复制"; return }
        if (!copy && folders.isEmpty() && videos.any { it.volumeName == volume && it.relativePath == normalized }) {
            message = "部分视频已经在目标文件夹中，请选择其他位置"; return
        }
        val operation: suspend () -> Unit = { transferItems(videos, folders, volume, normalized, copy) }
        if (copy || videos.isEmpty()) runOperation(operation) else request(SystemMediaAction.WRITE, videos, onWritten = operation)
    }

    private suspend fun transferItems(videos: List<VideoItem>, folders: List<FolderItem>, volume: String, path: String, copy: Boolean, exactFolderPath: Boolean = false) {
        val targets = if (folders.isEmpty()) listOf(null) else folders
        val live = repository.loadVideos()
        val records = store.load()
        val plannedPaths = HashSet<String>()
        val plans = targets.map { folder ->
            val target = if (folder == null || exactFolderPath) path else MediaPaths.child(path, folder.name)
            if (folder != null) {
                require(target != folder.relativePath || volume != folder.volumeName) { "文件夹位置未改变" }
                require(!(volume == folder.volumeName && target.startsWith(folder.relativePath, true))) { "不能将文件夹移入自身" }
                require(live.none { it.volumeName == volume && it.relativePath.equals(target, true) } &&
                    records.none { it.volumeName == volume && it.relativePath.equals(target, true) } &&
                    plannedPaths.add(target.lowercase(java.util.Locale.ROOT))) { "目标已有同名文件夹，请先重命名" }
            }
            folder to target
        }
        val entries = plans.flatMap { (folder, target) ->
            (if (folder == null) videos else videos.filter { it.bucketId == folder.id }).map { TransferEntry(it, volume, target) }
        }.distinctBy { it.video.uriString }
        val folderPlans = plans.mapNotNull { (folder, target) -> folder?.let {
            TransferFolder(it, volume, target, videos.none { v -> v.bucketId == it.id })
        } }
        executeTransfer(TransferPlan(entries, folderPlans, copy))
    }

    private suspend fun executeTransfer(plan: TransferPlan) {
        transferPlan = plan
        val task = TransferBatch(plan.entries, plan.copy)
        val batch = files.newBatch()
        transferTask = task
        try {
            task.run { entry, progress, committed ->
                if (plan.copy) batch.copy(entry.video, entry.volume, entry.path, progress, committed)
                else batch.move(entry.video, entry.volume, entry.path, committed)
            }
        } finally {
            // Reconcile completed atomic items even if cancellation arrives at publication.
            withContext(NonCancellable) {
                val destinations = task.report?.completed.orEmpty().mapTo(HashSet()) { it.volume to it.path }
                val affected = plan.folders.filter { it.wasEmpty || (it.volume to it.path) in destinations }
                if (affected.isNotEmpty()) {
                    val remaining = repository.loadVideos()
                    val used = remaining.mapTo(HashSet()) { it.bucketId }
                    val occupied = remaining.mapTo(HashSet()) { it.volumeName to it.relativePath.lowercase(java.util.Locale.ROOT) }
                    for (folder in affected) {
                        val oldLocation = folder.source.volumeName to folder.source.relativePath.lowercase(java.util.Locale.ROOT)
                        store.recordTransfer(folder.source.id, folder.volume, folder.path, used,
                            sourceVacated = !plan.copy && oldLocation !in occupied)
                    }
                }
            }
        }
    }
}
