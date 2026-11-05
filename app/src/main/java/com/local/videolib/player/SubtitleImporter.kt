package com.local.videolib.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.Format
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object SubtitleImporter {
    fun file(context: Context, fileName: String): File? = if (validSubtitleFileName(fileName))
        File(context.filesDir, "subtitles/$fileName").takeIf { it.isFile && it.length() in 1..MAX_SUBTITLE_BYTES.toLong() } else null

    suspend fun import(context: Context, uri: Uri): AttachedSubtitle = withContext(Dispatchers.IO) {
        require(uri.scheme == "content") { "请选择本地字幕文件" }
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val chunk = ByteArray(32 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(chunk)
                if (count < 0) break
                check(count > 0) { "无法读取字幕文件" }
                require(output.size().toLong() + count <= MAX_SUBTITLE_BYTES) { "字幕文件超过 8 MB" }
                output.write(chunk, 0, count)
            }
            output.toByteArray()
        } ?: throw IllegalArgumentException("无法读取字幕文件")
        val subtitle = normalizeSubtitle(name, bytes)
        val encoded = subtitle.text.toByteArray(Charsets.UTF_8)
        require(encoded.size <= MAX_SUBTITLE_BYTES) { "字幕文件超过 8 MB" }
        val parser = DefaultSubtitleParserFactory().create(Format.Builder().setSampleMimeType(subtitle.mimeType).build())
        var cues = 0
        val job = currentCoroutineContext()
        parser.parse(encoded, SubtitleParser.OutputOptions.allCues()) { result ->
            job.ensureActive()
            if (result.cues.isNotEmpty()) cues++
            require(cues <= 100_000) { "字幕条目过多" }
        }
        require(cues > 0) { "没有读取到有效字幕" }
        currentCoroutineContext().ensureActive()
        val directory = File(context.filesDir, "subtitles").apply { check(isDirectory || mkdirs()) }
        val fileName = "${UUID.randomUUID()}.${subtitle.extension}"
        val temporary = File.createTempFile("import-", ".tmp", directory)
        try {
            temporary.writeBytes(encoded)
            currentCoroutineContext().ensureActive()
            check(temporary.renameTo(File(directory, fileName))) { "字幕保存失败" }
        } finally { temporary.delete() }
        AttachedSubtitle(fileName, subtitle.mimeType, name.take(128))
    }
}
