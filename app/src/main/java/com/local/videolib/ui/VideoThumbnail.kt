package com.local.videolib.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository

/** Keep displayed bitmaps, but cancel queued loads while their page is stopped. */
@Composable
internal fun rememberVideoThumbnail(repository: VideoRepository, item: VideoItem?, sizePx: Int): State<Bitmap?> {
    val owner = LocalLifecycleOwner.current
    return produceState<Bitmap?>(null, repository, owner, item?.uriString, item?.dateModified, item?.sizeBytes, sizePx) {
        if (item == null) { value = null; return@produceState }
        var loaded = false
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!loaded) {
                val bitmap = repository.thumbnail(item, sizePx)
                value = bitmap
                loaded = bitmap != null
            }
        }
    }
}
