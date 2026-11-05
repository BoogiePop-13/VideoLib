package com.local.videolib.data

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
    var published = false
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
                    output.write(buffer, 0, count)
                    total += count
                    onProgress(total)
                }
                check(total > 0 && (expectedBytes <= 0 || total == expectedBytes)) { "源视频在复制期间发生变化，请重试" }
            }
        }
        currentCoroutineContext().ensureActive()
        publish()
        published = true
        onCommitted()
    } finally {
        if (!published) discard()
    }
}
