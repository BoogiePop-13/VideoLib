package com.local.videolib.player

import org.junit.Assert.*
import org.junit.Test

class NotificationCoverTest {
    @Test fun `midtones receive gentle compensation without changing white and black`() {
        val output = notificationCoverPixels(intArrayOf(0xff000000.toInt(), 0xff808080.toInt(), 0xffffffff.toInt()))
        assertEquals(0xff000000.toInt(), output[0])
        assertTrue((output[1] and 255) in 115..124)
        assertEquals(0xffffffff.toInt(), output[2])
    }

    @Test fun `neutral grays stay neutral and their order stays intact`() {
        val source = IntArray(256) { 0xff000000.toInt() or (it shl 16) or (it shl 8) or it }
        val output = notificationCoverPixels(source)
        for (i in output.indices) {
            assertEquals(output[i] and 255, (output[i] ushr 8) and 255)
            assertEquals(output[i] and 255, (output[i] ushr 16) and 255)
            if (i > 0) assertTrue((output[i] and 255) >= (output[i - 1] and 255))
        }
    }

    @Test fun `library thumbnail pixels are never modified`() {
        val source = intArrayOf(0xffc09070.toInt(), 0xff204060.toInt())
        val original = source.copyOf()
        val output = notificationCoverPixels(source)
        assertArrayEquals(original, source)
        assertNotSame(source, output)
        assertFalse(source.contentEquals(output))
    }

    @Test fun `transparency is flattened on black instead of becoming a white veil`() {
        val output = notificationCoverPixels(intArrayOf(0x00ffffff, 0x80ffffff.toInt()))
        assertEquals(0xff000000.toInt(), output[0])
        assertEquals(255, output[1] ushr 24)
        assertTrue((output[1] and 255) in 115..124)
    }
}
