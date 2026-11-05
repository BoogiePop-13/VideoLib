package com.local.videolib.player

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

internal const val MAX_SUBTITLE_BYTES = 8 * 1024 * 1024
internal data class NormalizedSubtitle(val extension: String, val mimeType: String, val text: String)
internal data class AttachedSubtitle(val fileName: String, val mimeType: String, val label: String)

internal fun validSubtitleFileName(name: String): Boolean = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(srt|vtt|ass)").matches(name)

internal fun normalizeSubtitle(name: String, bytes: ByteArray): NormalizedSubtitle {
    require(bytes.isNotEmpty() && bytes.size <= MAX_SUBTITLE_BYTES) { "字幕文件为空或超过 8 MB" }
    val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT).let { if (it == "ssa") "ass" else it }
    val mime = when (extension) {
        "srt" -> "application/x-subrip"
        "vtt" -> "text/vtt"
        "ass" -> "text/x-ssa"
        else -> throw IllegalArgumentException("请选择 SRT、VTT、ASS 或 SSA 字幕")
    }
    val utf16 = bytes.size >= 2 && ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) || (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))
    val text = if (utf16) bytes.toString(Charsets.UTF_16) else try {
        Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: java.nio.charset.CharacterCodingException) { bytes.toString(Charset.forName("GB18030")) }
    val normalized = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    require('\u0000' !in normalized) { "字幕编码无法识别" }
    val valid = when (extension) {
        "srt" -> Regex("\\d+:\\d{2}:\\d{2}[,.]\\d{1,3}\\s*-->\\s*\\d+:\\d{2}:\\d{2}[,.]\\d{1,3}").containsMatchIn(normalized)
        "vtt" -> normalized.trimStart().startsWith("WEBVTT")
        else -> normalized.contains("[Events]", true) && normalized.contains("Dialogue:", true)
    }
    require(valid) { "字幕内容与格式不匹配，无法导入" }
    return NormalizedSubtitle(extension, mime, normalized)
}

internal fun clampSubtitleDelay(delayMs: Int): Int = delayMs.coerceIn(-5000, 5000)
internal fun shiftedSubtitleTime(positionUs: Long, delayMs: Int): Long {
    val offset = clampSubtitleDelay(delayMs).toLong() * 1000
    return when {
        offset > 0 && positionUs < Long.MIN_VALUE + offset -> Long.MIN_VALUE
        offset < 0 && positionUs > Long.MAX_VALUE + offset -> Long.MAX_VALUE
        else -> positionUs - offset
    }
}
