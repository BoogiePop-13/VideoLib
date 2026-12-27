package com.local.videolib.data

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** A pending row is either fully published or discarded; source access is read-only. */
internal suspend fun copyPendingVideo(
    expectedBytes: Long,
    source: () -> InputStream?,
    destination: () -> OutputStream?,
    publish: () -> Unit,
    discard: () -> Unit,
    onProgress: (Long) -> Unit = {},
    onCommitted: () -> Unit = {},
) {
    try {
        source().use { input ->
            requireNotNull(input) { "无法读取源视频" }
            destination().use { output ->
                requireNotNull(output) { "无法写入副本" }
                val buffer = ByteArray(256 * 1024)
                var total = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count == 0) throw IOException("源视频读取没有进展")
                    // 已知大小时不把超出的数据写进副本，防止持续增长的源文件占满空间。
                    check(expectedBytes <= 0 || count <= expectedBytes - total) { "源视频在复制期间发生变化，请重试" }
                    output.write(buffer, 0, count)
                    total += count
                    onProgress(total)
                }
                check(total > 0 && (expectedBytes <= 0 || total == expectedBytes)) { "源视频在复制期间发生变化，请重试" }
            }
        }
        currentCoroutineContext().ensureActive()
        publish()
    } catch (failure: Throwable) {
        // 清理失败也要保留原始异常，尤其不能把用户取消误报成复制失败。
        try {
            discard()
        } catch (cleanup: Throwable) {
            failure.addSuppressed(cleanup)
        }
        throw failure
    }
    // 副本发布后，即使进度回调失败也不能再删除。
    onCommitted()
}
