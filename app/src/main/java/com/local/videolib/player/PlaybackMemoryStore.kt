package com.local.videolib.player

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

/** mediaId remains stable when a library video is renamed or moved. External URIs use their own mediaId. */
internal class PlaybackMemoryStore(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences("playback_memory", Context.MODE_PRIVATE))

    fun preference(key: String): PlaybackPreference = PlaybackPreference(
        prefs.getFloat("speed:$key", 1f), prefs.getInt("fit:$key", 0)).validated()

    fun saveSpeed(key: String, speed: Float) {
        if (key.isNotBlank()) prefs.edit().putFloat("speed:$key", PlaybackPreference(speed).validated().speed).apply()
    }

    fun saveResizeMode(key: String, mode: Int) {
        if (key.isNotBlank()) prefs.edit().putInt("fit:$key", PlaybackPreference(resizeMode = mode).validated().resizeMode).apply()
    }

    fun bookmarks(key: String): List<VideoBookmark> = decodeBookmarks(prefs.getString("marks:$key", "").orEmpty())

    fun subtitleDelay(key: String): Int = clampSubtitleDelay(prefs.getInt("subtitle-delay:$key", 0))
    fun saveSubtitleDelay(key: String, delay: Int) { if (key.isNotBlank()) prefs.edit().putInt("subtitle-delay:$key", clampSubtitleDelay(delay)).apply() }
    fun subtitlesDisabled(key: String): Boolean = prefs.getBoolean("subtitle-off:$key", false)
    fun saveSubtitlesDisabled(key: String, disabled: Boolean) { if (key.isNotBlank()) prefs.edit().putBoolean("subtitle-off:$key", disabled).apply() }
    fun attachedSubtitle(key: String): AttachedSubtitle? {
        val file = prefs.getString("subtitle-file:$key", null) ?: return null
        val mime = prefs.getString("subtitle-mime:$key", null) ?: return null
        if (!validSubtitleFileName(file) || mime !in setOf("application/x-subrip", "text/vtt", "text/x-ssa")) return null
        return AttachedSubtitle(file, mime, prefs.getString("subtitle-label:$key", "外挂字幕").orEmpty())
    }
    fun saveAttachedSubtitle(key: String, subtitle: AttachedSubtitle) {
        require(key.isNotBlank() && validSubtitleFileName(subtitle.fileName))
        check(prefs.edit().putString("subtitle-file:$key", subtitle.fileName).putString("subtitle-mime:$key", subtitle.mimeType)
            .putString("subtitle-label:$key", subtitle.label.take(128)).commit()) { "字幕保存失败" }
    }

    fun add(key: String, positionMs: Long): List<VideoBookmark> = update(key) {
        addBookmark(it, positionMs, UUID.randomUUID().toString())
    }

    fun rename(key: String, id: String, title: String): List<VideoBookmark> = update(key) { marks ->
        marks.map { if (it.id == id) it.copy(title = title.trim().take(200).ifBlank { it.title }) else it }
    }

    fun delete(key: String, id: String): List<VideoBookmark> = update(key) { it.filterNot { mark -> mark.id == id } }

    private fun update(key: String, transform: (List<VideoBookmark>) -> List<VideoBookmark>): List<VideoBookmark> {
        require(key.isNotBlank())
        val marks = transform(bookmarks(key))
        check(prefs.edit().putString("marks:$key", encodeBookmarks(marks)).commit()) { "标记保存失败，请重试" }
        return marks
    }
}
