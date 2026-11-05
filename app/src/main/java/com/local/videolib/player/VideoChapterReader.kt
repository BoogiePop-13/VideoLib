package com.local.videolib.player

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel

internal data class VideoChapter(val positionMs: Long, val title: String)

/** Reads metadata only, seeking over media payloads. Limits also apply to malformed external files.
 * MP4 chpl: FFmpeg libavformat/mov.c mov_read_chpl (timestamps are 100ns).
 * Matroska: https://www.matroska.org/technical/elements.html (ChapterTimeStart is ns).
 */
internal class VideoChapterReader(private val channel: SeekableByteChannel, private val checkCancelled: () -> Unit = {}) {
    private val size = channel.size()
    private var budget = 4 * 1024 * 1024
    private var elementsLeft = 100_000
    private data class Element(val id: Long, val start: Long, val end: Long, val unknown: Boolean = false)

    fun read(): List<VideoChapter> = try {
        val chapters = if (size < 8) emptyList() else if (unsigned(0, 4) == 0x1A45DFA3L) matroska() else mp4(0, size, 0)
        chapters.filter { it.positionMs >= 0 }.distinctBy { it.positionMs }.sortedBy { it.positionMs }.take(2000)
    } catch (_: IOException) { emptyList() }
      catch (_: IllegalArgumentException) { emptyList() }

    private fun bytes(position: Long, count: Int): ByteArray {
        checkCancelled()
        if (count < 0 || count > budget || position < 0 || position > size - count) throw IOException("Invalid metadata range")
        budget -= count
        val buffer = ByteBuffer.allocate(count)
        channel.position(position)
        while (buffer.hasRemaining()) {
            checkCancelled()
            if (channel.read(buffer) <= 0) throw IOException("Truncated metadata")
        }
        return buffer.array()
    }

    private fun unsigned(position: Long, count: Int): Long {
        if (count !in 1..8) throw IOException("Invalid integer size")
        return bytes(position, count).fold(0L) { value, byte -> (value shl 8) or (byte.toLong() and 255) }
            .also { if (it < 0) throw IOException("Integer overflow") }
    }

    private fun visit() { if (--elementsLeft < 0) throw IOException("Too many metadata elements") }

    private fun mp4(start: Long, end: Long, depth: Int): List<VideoChapter> {
        if (depth > 12) throw IOException("Metadata nesting limit")
        var cursor = start
        val result = mutableListOf<VideoChapter>()
        while (cursor < end) {
            visit()
            if (end - cursor < 8) throw IOException("Truncated atom")
            var length = unsigned(cursor, 4)
            val type = String(bytes(cursor + 4, 4), Charsets.US_ASCII)
            var header = 8L
            if (length == 1L) { length = unsigned(cursor + 8, 8); header = 16 }
            if (length == 0L) length = end - cursor
            if (length < header || length > end - cursor) throw IOException("Invalid atom size")
            val data = cursor + header
            val atomEnd = cursor + length
            when (type) {
                "moov", "udta" -> result += mp4(data, atomEnd, depth + 1)
                "meta" -> if (atomEnd - data >= 4) result += mp4(data + 4, atomEnd, depth + 1)
                "chpl" -> result += chpl(data, atomEnd)
            }
            cursor = atomEnd
        }
        return result
    }

    private fun chpl(start: Long, end: Long): List<VideoChapter> {
        if (end - start !in 5..100_000) throw IOException("Invalid chapter atom")
        val data = ByteBuffer.wrap(bytes(start, (end - start).toInt()))
        val version = data.get().toInt() and 255
        data.position(4)
        if (version > 0) { if (data.remaining() < 5) throw IOException("Truncated chapters"); data.int }
        val count = data.get().toInt() and 255
        return List(count) { index ->
            if (data.remaining() < 9) throw IOException("Truncated chapter")
            val time = data.long
            val length = data.get().toInt() and 255
            if (time < 0 || length > data.remaining()) throw IOException("Invalid chapter")
            val name = ByteArray(length).also { data.get(it) }.toString(Charsets.UTF_8).trim('\u0000', ' ')
            VideoChapter(time / 10_000, name.ifBlank { "章节 ${index + 1}" })
        }
    }

    private fun vint(position: Long, keepMarker: Boolean): Pair<Long, Int> {
        val first = unsigned(position, 1).toInt()
        val width = (1..8).firstOrNull { first and (0x80 shr (it - 1)) != 0 } ?: throw IOException("Invalid EBML integer")
        var value = if (keepMarker) first.toLong() else (first and ((0x80 shr (width - 1)) - 1)).toLong()
        if (width > 1) for (byte in bytes(position + 1, width - 1)) value = (value shl 8) or (byte.toLong() and 255)
        return value to width
    }

    private fun element(position: Long, end: Long): Element {
        visit()
        val (id, idSize) = vint(position, true)
        val (length, lengthSize) = vint(position + idSize, false)
        val data = position + idSize + lengthSize
        val unknown = length == (1L shl (7 * lengthSize)) - 1
        if (data > end || (!unknown && length > end - data)) throw IOException("Invalid EBML range")
        return Element(id, data, if (unknown) end else data + length, unknown)
    }

    private fun children(parent: Element): List<Element> {
        var cursor = parent.start
        val result = mutableListOf<Element>()
        while (cursor < parent.end) {
            val child = element(cursor, parent.end)
            result += child
            if (child.unknown) break
            cursor = child.end
        }
        return result
    }

    private fun number(element: Element): Long = unsigned(element.start, (element.end - element.start).toInt())
    private fun flag(items: List<Element>, id: Long, fallback: Boolean = false): Boolean =
        items.firstOrNull { it.id == id }?.let { number(it) != 0L } ?: fallback

    private fun matroska(): List<VideoChapter> {
        val segment = children(Element(0, 0, size)).firstOrNull { it.id == 0x18538067L } ?: return emptyList()
        val targets = mutableSetOf<Long>()
        var cursor = segment.start
        while (cursor < segment.end) {
            val child = element(cursor, segment.end)
            if (child.id == 0x1043A770L) return editions(child)
            if (child.id == 0x114D9B74L) {
                for (seek in children(child).filter { it.id == 0x4DBBL }) {
                    val entries = children(seek)
                    val seekId = entries.firstOrNull { it.id == 0x53ABL }?.let(::number)
                    val offset = entries.firstOrNull { it.id == 0x53ACL }?.let(::number)
                    if (seekId == 0x1043A770L && offset != null && offset < segment.end - segment.start) targets += segment.start + offset
                }
            }
            if (child.unknown) break
            cursor = child.end
        }
        for (target in targets) {
            val chapter = element(target, segment.end)
            if (chapter.id == 0x1043A770L) return editions(chapter)
        }
        return emptyList()
    }

    private fun editions(chapters: Element): List<VideoChapter> {
        val editions = children(chapters).filter { it.id == 0x45B9L }.map(::children)
            .filter { !flag(it, 0x45BD) && !flag(it, 0x45DD) }
        val selected = editions.firstOrNull { flag(it, 0x45DB) } ?: editions.firstOrNull() ?: return emptyList()
        return selected.filter { it.id == 0xB6L }.flatMap { atom(it, 0) }
    }

    private fun atom(chapter: Element, depth: Int): List<VideoChapter> {
        if (depth > 12) throw IOException("Chapter nesting limit")
        val items = children(chapter)
        if (flag(items, 0x98) || !flag(items, 0x4598, true) || items.any { it.id == 0x6E67L }) return emptyList()
        val time = items.firstOrNull { it.id == 0x91L }?.let(::number)
        val display = items.firstOrNull { it.id == 0x80L }?.let(::children)?.firstOrNull { it.id == 0x85L }
        val title = display?.let {
            if (it.end - it.start > 4096) throw IOException("Chapter title limit")
            bytes(it.start, (it.end - it.start).toInt()).toString(Charsets.UTF_8).trim('\u0000', ' ')
        }.orEmpty()
        val self = time?.let { listOf(VideoChapter(it / 1_000_000, title.ifBlank { "章节 ${formatTime(it / 1_000_000)}" })) }.orEmpty()
        return self + items.filter { it.id == 0xB6L }.flatMap { atom(it, depth + 1) }
    }
}
