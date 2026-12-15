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

private const val WAITING_KEYS = "history_waiting_keys_v1"
private val legacyPosition = Regex("pos_([0-9]+)")
private val legacyMemory = Regex("(?:speed|fit|marks|subtitle-(?:delay|off|file|mime|label)):([0-9]+)")

/** Only retry missing rows. A known ID collision cannot become a match by ejecting a card. */
internal fun migratePlaybackHistory(context: Context, videos: List<VideoItem>, fullAccess: Boolean) {
    if (!fullAccess || videos.isEmpty()) return
    val positions = context.getSharedPreferences("video_prefs", Context.MODE_PRIVATE)
    val memory = context.getSharedPreferences("playback_memory", Context.MODE_PRIVATE)
    val positionKeys = positions.getStringSet(WAITING_KEYS, null)
    val memoryKeys = memory.getStringSet(WAITING_KEYS, null)
    if (positionKeys?.isEmpty() == true && memoryKeys?.isEmpty() == true) return
    val wanted = hashSetOf<Long>()
    val pending = listOf(
        Triple(positions, legacyPosition, positionKeys),
        Triple(memory, legacyMemory, memoryKeys),
    ).mapNotNull { (prefs, pattern, waiting) ->
        if (waiting?.isEmpty() == true) return@mapNotNull null
        val entries = (waiting ?: prefs.all.keys).mapNotNull { key ->
            val id = pattern.matchEntire(key)?.groupValues?.get(1)?.toLongOrNull()
            if (id == null) null else {
                wanted.add(id)
                key to id
            }
        }
        prefs to entries
    }
    val unique = HashMap<Long, String?>()
    if (wanted.isNotEmpty()) for (video in videos) {
        if (video.id !in wanted) continue
        unique[video.id] = if (unique.containsKey(video.id)) null else video.uriString
    }
    for ((prefs, entries) in pending) {
        if (prefs.contains(WAITING_KEYS) && entries.none { it.second in unique }) continue
        val values = prefs.all
        val missing = mutableSetOf<String>()
        prefs.edit {
            for ((key, id) in entries) {
                val value = values[key] ?: continue
                if (id !in unique) missing.add(key)
                val uri = unique[id] ?: continue
                val target = key.dropLast(id.toString().length) + uri
                if (!prefs.contains(target) && copyHistoryValue(target, value)) remove(key)
            }
            putStringSet(WAITING_KEYS, missing)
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
