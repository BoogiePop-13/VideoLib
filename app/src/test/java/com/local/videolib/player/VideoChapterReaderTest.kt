package com.local.videolib.player

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class VideoChapterReaderTest {
    private fun read(bytes: ByteArray): List<VideoChapter> {
        val file = Files.createTempFile("chapters", ".bin")
        try {
            Files.write(file, bytes)
            return Files.newByteChannel(file).use { VideoChapterReader(it).read() }
        } finally { Files.delete(file) }
    }

    private fun mp4(type: String, data: ByteArray): ByteArray = ByteBuffer.allocate(data.size + 8)
        .putInt(data.size + 8).put(type.toByteArray()).put(data).array()

    private fun chpl(version: Int): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(version shl 24)
            if (version > 0) out.writeInt(0)
            out.writeByte(2)
            for ((time, title) in listOf(0L to "序章", 6_000_000_000L to "正片")) {
                out.writeLong(time); val text = title.toByteArray(); out.writeByte(text.size); out.write(text)
            }
        }
        return mp4("chpl", bytes.toByteArray())
    }

    @Test fun `MP4 chapter versions are read after media payload with 100 nanosecond timescale`() {
        for (version in listOf(0, 1)) {
            val file = mp4("ftyp", "isom0000".toByteArray()) + mp4("mdat", ByteArray(5_000_000)) +
                mp4("moov", mp4("udta", chpl(version)))
            assertEquals(listOf(VideoChapter(0, "序章"), VideoChapter(600_000, "正片")), read(file))
        }
    }

    private fun id(value: Long): ByteArray {
        val bytes = ByteBuffer.allocate(8).putLong(value).array()
        return bytes.dropWhile { it == 0.toByte() }.toByteArray()
    }
    private fun ebml(type: Long, data: ByteArray): ByteArray {
        val size = if (data.size < 127) byteArrayOf((data.size or 0x80).toByte())
            else byteArrayOf(((data.size shr 8) or 0x40).toByte(), data.size.toByte())
        return id(type) + size + data
    }
    private fun atom(timeNs: Long, title: String, extra: ByteArray = byteArrayOf()): ByteArray =
        ebml(0xB6, ebml(0x91, ByteBuffer.allocate(8).putLong(timeNs).array()) +
            ebml(0x80, ebml(0x85, title.toByteArray())) + extra)

    @Test fun `Matroska chapter times are nanoseconds and hidden or disabled chapters are skipped`() {
        val edition = ebml(0x45B9, atom(120_000_000_000L, "第二章") + atom(0, "开始") +
            atom(1_000_000_000, "隐藏", ebml(0x98, byteArrayOf(1))) +
            atom(2_000_000_000, "禁用", ebml(0x4598, byteArrayOf(0))))
        val file = ebml(0x1A45DFA3, byteArrayOf()) + ebml(0x18538067, ebml(0x1043A770, edition))
        assertEquals(listOf(VideoChapter(0, "开始"), VideoChapter(120_000, "第二章")), read(file))
    }

    @Test fun `SeekHead locates chapters beyond unknown size cluster`() {
        val chapters = ebml(0x1043A770, ebml(0x45B9, atom(3_000_000_000L, "章节")))
        fun seek(position: Long) = ebml(0x114D9B74, ebml(0x4DBB,
            ebml(0x53AB, id(0x1043A770)) + ebml(0x53AC, ByteBuffer.allocate(8).putLong(position).array())))
        val unknownCluster = id(0x1F43B675) + byteArrayOf(0xFF.toByte()) + ByteArray(100)
        val head = seek(seek(0).size.toLong() + unknownCluster.size)
        val file = ebml(0x1A45DFA3, byteArrayOf()) + id(0x18538067) + byteArrayOf(0xFF.toByte()) + head + unknownCluster + chapters
        assertEquals(listOf(VideoChapter(3000, "章节")), read(file))
    }

    @Test fun `malformed or truncated metadata yields no chapters and does not loop`() {
        for (bytes in listOf(byteArrayOf(), ByteArray(32), mp4("moov", chpl(1).dropLast(2).toByteArray()),
            id(0x1A45DFA3) + byteArrayOf(0), ByteBuffer.allocate(16).putInt(1).put("moov".toByteArray()).putLong(Long.MAX_VALUE).array())) {
            assertTrue(read(bytes).isEmpty())
        }
    }
}
