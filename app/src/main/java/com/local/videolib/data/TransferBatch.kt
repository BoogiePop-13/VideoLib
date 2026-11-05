package com.local.videolib.data

import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TransferEntry(val video: VideoItem, val volume: String, val path: String)
data class TransferFailure(val entry: TransferEntry, val reason: String)
data class TransferReport(
    val entries: List<TransferEntry>,
    val completed: List<TransferEntry>,
    val failures: List<TransferFailure>,
    val cancelled: Boolean,
) {
    val retryEntries: List<TransferEntry> get() {
        val done = completed.mapTo(HashSet()) { it.video.uriString }
        return entries.filter { it.video.uriString !in done }
    }
    val pendingCount: Int get() = entries.size - completed.size - failures.size
}

data class TransferProgress(
    val copy: Boolean,
    val totalCount: Int,
    val totalBytes: Long,
    val completedCount: Int = 0,
    val failedCount: Int = 0,
    val currentIndex: Int = 0,
    val currentName: String = "",
    val bytesProcessed: Long = 0,
    val cancelling: Boolean = false,
    val running: Boolean = true,
) {
    val fraction: Float? get() = when {
        totalCount == 0 -> 1f
        copy && totalBytes > 0 -> (bytesProcessed.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f)
        !copy -> ((completedCount + failedCount).toFloat() / totalCount).coerceIn(0f, 1f)
        else -> null
    }
}

/** Commits are recorded inside the file operation, before cancellation can cross a dispatcher. */
class TransferBatch(val entries: List<TransferEntry>, val copy: Boolean) {
    private val completed = LinkedHashSet<String>()
    private val failures = mutableListOf<TransferFailure>()
    private val _progress = MutableStateFlow(TransferProgress(copy, entries.size, entries.sumOf { it.video.sizeBytes.coerceAtLeast(0) }))
    val progress: StateFlow<TransferProgress> = _progress.asStateFlow()
    var report: TransferReport? = null
        private set

    fun requestCancellation() { _progress.update { it.copy(cancelling = true) } }

    suspend fun run(operation: suspend (TransferEntry, (Long) -> Unit, () -> Unit) -> Unit): TransferReport {
        var cancelled = false
        var committedBytes = 0L
        try {
            entries.forEachIndexed { index, entry ->
                currentCoroutineContext().ensureActive()
                var currentBytes = 0L
                var lastUpdate = 0L
                _progress.update { it.copy(currentIndex = index + 1, currentName = entry.video.name, bytesProcessed = committedBytes) }
                try {
                    operation(entry, { bytes ->
                        val now = System.nanoTime()
                        val first = currentBytes == 0L
                        currentBytes = bytes.coerceAtLeast(0)
                        if (first || now - lastUpdate >= 100_000_000L || bytes >= entry.video.sizeBytes) {
                            lastUpdate = now
                            _progress.update { it.copy(bytesProcessed = committedBytes + currentBytes) }
                        }
                    }, {
                        if (completed.add(entry.video.uriString)) {
                            committedBytes += entry.video.sizeBytes.coerceAtLeast(0)
                            _progress.update { it.copy(completedCount = completed.size, bytesProcessed = committedBytes) }
                        }
                    })
                    check(entry.video.uriString in completed) { "文件操作未完成" }
                } catch (error: CancellationException) { throw error }
                catch (error: Exception) {
                    if (entry.video.uriString !in completed) failures += TransferFailure(entry, when (error) {
                        is SecurityException -> "没有读写权限，请重新授权"
                        is FileNotFoundException -> "源视频已不存在或无法读取"
                        is IOException -> "读写失败，请检查剩余空间和存储设备"
                        is IllegalArgumentException -> error.message?.take(160) ?: "源文件或目标位置已变化"
                        else -> "无法完成该文件操作"
                    })
                    _progress.update { it.copy(failedCount = failures.size, bytesProcessed = committedBytes) }
                }
            }
        } catch (_: CancellationException) { cancelled = true }
        return TransferReport(entries, entries.filter { it.video.uriString in completed }, failures.toList(), cancelled).also {
            report = it
            _progress.update { it.copy(running = false, bytesProcessed = committedBytes) }
        }
    }
}
