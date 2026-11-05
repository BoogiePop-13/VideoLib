package com.local.videolib.player

import java.util.Base64

internal data class PlaybackPreference(val speed: Float = 1f, val resizeMode: Int = 0) {
    fun validated() = PlaybackPreference(speed.takeIf { it.isFinite() && it in 0.5f..2f } ?: 1f,
        resizeMode.takeIf { it in setOf(0, 3, 4) } ?: 0) // Media3 FIT, FILL, ZOOM
}

internal data class VideoBookmark(val id: String, val positionMs: Long, val title: String)

internal fun encodeBookmarks(marks: List<VideoBookmark>): String = marks.joinToString("\n") {
    "${it.id}\t${it.positionMs}\t${Base64.getEncoder().encodeToString(it.title.toByteArray(Charsets.UTF_8))}"
}

internal fun decodeBookmarks(value: String): List<VideoBookmark> = value.lineSequence().take(2000).mapNotNull { row ->
    runCatching {
        val fields = row.split('\t', limit = 3)
        require(fields.size == 3 && fields[0].isNotBlank())
        val position = fields[1].toLong().also { require(it >= 0) }
        VideoBookmark(fields[0], position, String(Base64.getDecoder().decode(fields[2]), Charsets.UTF_8).take(200))
    }.getOrNull()
}.distinctBy { it.id }.sortedBy { it.positionMs }.toList()

internal fun addBookmark(marks: List<VideoBookmark>, positionMs: Long, id: String): List<VideoBookmark> {
    val position = positionMs.coerceAtLeast(0)
    if (marks.any { it.positionMs / 1000 == position / 1000 } || marks.size >= 2000) return marks
    return (marks + VideoBookmark(id, position, "标记 ${formatTime(position)}")).sortedBy { it.positionMs }
}

internal fun visibleBookmarks(marks: List<VideoBookmark>, durationMs: Long): List<VideoBookmark> =
    marks.filter { durationMs <= 0 || it.positionMs <= durationMs }
