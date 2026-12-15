package com.local.videolib.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.Base64

internal const val LIBRARY_URI_PREFIX = "content://media/"

internal fun thumbnailKey(item: VideoItem, bucket: Int): String {
    val volume = Base64.getUrlEncoder().withoutPadding().encodeToString(item.volumeName.toByteArray())
    return "v2_v${volume}_${item.id}_${item.dateModified}_${item.sizeBytes}_$bucket"
}

private const val MIGRATED = "history_uri_keys_v1"
private val legacyPosition = Regex("pos_([0-9]+)")
private val legacyMemory = Regex("(?:speed|fit|marks|subtitle-(?:delay|off|file|mime|label)):([0-9]+)")

/** Run before publishing the first complete library. Never guess when grants are partial or IDs collide. */
internal fun migratePlaybackHistory(context: Context, videos: List<VideoItem>, fullAccess: Boolean) {
    if (!fullAccess || videos.isEmpty()) return
    val positions = context.getSharedPreferences("video_prefs", Context.MODE_PRIVATE)
    val memory = context.getSharedPreferences("playback_memory", Context.MODE_PRIVATE)
    if (positions.getBoolean(MIGRATED, false) && memory.getBoolean(MIGRATED, false)) return
    val legacy = listOf(positions to legacyPosition, memory to legacyMemory).filterNot { it.first.getBoolean(MIGRATED, false) }
    val pending = legacy.associate { (prefs, pattern) ->
        prefs to prefs.all.mapNotNull { (key, value) ->
            val id = pattern.matchEntire(key)?.groupValues?.get(1)?.toLongOrNull() ?: return@mapNotNull null
            Triple(key, id, value)
        }
    }
    val wanted = pending.values.flatten().mapTo(HashSet()) { it.second }
    val unique = HashMap<Long, String?>()
    if (wanted.isNotEmpty()) for (video in videos) {
        if (video.id !in wanted) continue
        unique[video.id] = if (unique.containsKey(video.id)) null else video.uriString
    }
    for ((prefs, entries) in pending) {
        prefs.edit {
            for ((key, id, value) in entries) {
                // Keep missing and ambiguous legacy rows intact. Never assign them on card removal.
                val uri = unique[id] ?: continue
                val target = key.dropLast(id.toString().length) + uri
                if (prefs.contains(target)) continue
                if (copyHistoryValue(target, value)) remove(key)
            }
            putBoolean(MIGRATED, true)
        }
    }
}

private fun SharedPreferences.Editor.copyHistoryValue(key: String, value: Any?): Boolean {
    when (value) {
        is Long -> putLong(key, value)
        is Int -> putInt(key, value)
        is Boolean -> putBoolean(key, value)
        is Float -> putFloat(key, value)
        is String -> putString(key, value)
        else -> return false
    }
    return true
}
