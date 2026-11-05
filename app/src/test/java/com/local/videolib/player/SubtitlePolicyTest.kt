package com.local.videolib.player

import java.nio.charset.Charset
import org.junit.Assert.*
import org.junit.Test

class SubtitlePolicyTest {
    @Test fun `subtitle import validates format content size and local filename`() {
        val srt = "1\n00:00:01,000 --> 00:00:03,000\n你好\n"
        val result = normalizeSubtitle("test.SRT", srt.toByteArray())
        assertEquals("application/x-subrip", result.mimeType)
        assertTrue(result.text.contains("你好"))
        assertEquals("text/vtt", normalizeSubtitle("a.vtt", "WEBVTT\n\n00:01.000 --> 00:02.000\nHi".toByteArray()).mimeType)
        assertEquals("text/x-ssa", normalizeSubtitle("a.ass", "[Script Info]\n[Events]\nDialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,Hi".toByteArray()).mimeType)
        assertThrows(IllegalArgumentException::class.java) { normalizeSubtitle("a.exe", srt.toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { normalizeSubtitle("a.srt", "random text".toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { normalizeSubtitle("a.srt", ByteArray(8 * 1024 * 1024 + 1)) }
        assertFalse(validSubtitleFileName("../a.srt"))
        assertTrue(validSubtitleFileName("123e4567-e89b-12d3-a456-426614174000.srt"))
    }
    @Test fun `UTF16 and GB18030 subtitles are normalized to unicode`() {
        val text = "1\n00:00:01,000 --> 00:00:03,000\n中文字幕"
        assertTrue(normalizeSubtitle("a.srt", text.toByteArray(Charsets.UTF_16)).text.contains("中文字幕"))
        assertTrue(normalizeSubtitle("a.srt", text.toByteArray(Charset.forName("GB18030"))).text.contains("中文字幕"))
    }
    @Test fun `positive subtitle delay reads an earlier text clock without shifting video clock`() {
        assertEquals(900_000L, shiftedSubtitleTime(1_000_000, 100))
        assertEquals(1_200_000L, shiftedSubtitleTime(1_000_000, -200))
        assertEquals(-100_000L, shiftedSubtitleTime(0, 100))
        assertEquals(5_000, clampSubtitleDelay(100_000))
        assertEquals(-5_000, clampSubtitleDelay(-100_000))
    }
}
