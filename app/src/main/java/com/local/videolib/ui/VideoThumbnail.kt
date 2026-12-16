package com.local.videolib.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.local.videolib.data.VideoItem
import com.local.videolib.data.VideoRepository

/** Keep displayed bitmaps, but cancel queued loads while their page is stopped. */
@Composable
internal fun rememberVideoThumbnail(repository: VideoRepository, item: VideoItem?, sizePx: Int): State<Bitmap?> {
    val owner = LocalLifecycleOwner.current
    val thumbnail = remember(repository, item?.uriString, item?.dateModified, item?.sizeBytes, sizePx) {
        mutableStateOf(item?.let { repository.cachedThumbnail(it, sizePx) })
    }
    LaunchedEffect(owner, thumbnail) {
        if (item == null) return@LaunchedEffect
        var loaded = false
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!loaded) {
                repository.thumbnail(item, sizePx)?.let {
                    thumbnail.value = it
                    loaded = true
                }
            }
        }
    }
    return thumbnail
}
