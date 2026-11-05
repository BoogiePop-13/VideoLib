package com.local.videolib.player

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal suspend fun readVideoChapters(context: Context, uri: Uri): List<VideoChapter> = withContext(Dispatchers.IO) {
    val job = currentCoroutineContext()
    try {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext emptyList()
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { stream ->
            VideoChapterReader(stream.channel) { job.ensureActive() }.read()
        }
    } catch (cancelled: CancellationException) { throw cancelled }
      catch (_: Exception) { emptyList() } // Optional metadata must not interrupt playback.
}
