package com.local.videolib.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.local.videolib.data.VideoItem
import java.util.Locale

internal data class VideoShareOptions(val action: String, val mimeType: String)

internal fun videoShareOptions(mimeTypes: List<String>): VideoShareOptions? {
    if (mimeTypes.isEmpty()) return null
    val commonType = mimeTypes.map { it.trim().lowercase(Locale.ROOT) }.distinct().singleOrNull()
    val type = commonType?.takeIf { it.startsWith("video/") && it.length > 6 } ?: "video/*"
    val action = if (mimeTypes.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
    return VideoShareOptions(action, type)
}

internal fun shareVideos(context: Context, videos: List<VideoItem>) {
    val options = videoShareOptions(videos.map { it.mimeType }) ?: return
    val uris = ArrayList(videos.map { it.uri })
    val sharedClipData = ClipData("视频", arrayOf(options.mimeType), ClipData.Item(uris.first()))
    for (index in 1 until uris.size) {
        sharedClipData.addItem(ClipData.Item(uris[index]))
    }
    val intent = Intent(options.action).apply {
        type = options.mimeType
        if (options.action == Intent.ACTION_SEND) {
            putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        clipData = sharedClipData
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "分享"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有找到可用的分享应用", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, "无法分享所选视频，请检查访问权限后重试", Toast.LENGTH_LONG).show()
    }
}
