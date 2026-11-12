package com.local.videolib.data

import java.io.IOException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ThumbnailDiskCacheTest {
    @get:Rule val temporary = TemporaryFolder()
    private fun key(id: Int) = "v2_${id}_0_1_300"

    @Test fun `every write stays within the byte budget without a library refresh`() {
        val cache = ThumbnailDiskCache(temporary.newFolder(), 10)
        repeat(30) { index ->
            assertTrue(cache.put(key(index)) { it.writeBytes(ByteArray(3) { index.toByte() }) })
            assertTrue(cache.stats().second <= 10L)
        }
        assertEquals(3 to 9L, cache.stats())
        assertNotNull(cache.read(key(29)))
        assertNull(cache.read(key(0)))
    }

    @Test fun `recent disk access survives reopening and protects an entry from eviction`() {
        val directory = temporary.newFolder()
        val cache = ThumbnailDiskCache(directory, 9, clock = { 1000L })
        cache.put(key(1)) { it.writeBytes(ByteArray(3)) }
        cache.put(key(2)) { it.writeBytes(ByteArray(3)) }
        cache.read(key(1))
        val reopened = ThumbnailDiskCache(directory, 9, clock = { 1000L })
        reopened.put(key(3)) { it.writeBytes(ByteArray(4)) }
        assertNotNull(reopened.read(key(1)))
        assertNull(reopened.read(key(2)))
        assertNotNull(reopened.read(key(3)))
        assertEquals(2 to 7L, reopened.stats())
    }

    @Test fun `failed replacement preserves the last complete thumbnail`() {
        val directory = temporary.newFolder()
        val cache = ThumbnailDiskCache(directory, 100)
        cache.put(key(1)) { it.writeBytes(byteArrayOf(1, 2, 3)) }
        val failed = runCatching { cache.put(key(1)) { file -> file.writeBytes(byteArrayOf(4)); throw IOException("full") } }
        assertTrue(failed.isFailure)
        assertArrayEquals(byteArrayOf(1, 2, 3), cache.read(key(1)))
        assertTrue(directory.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
    }

    @Test fun `oversized replacement is not retained or served as stale content`() {
        val cache = ThumbnailDiskCache(temporary.newFolder(), 8)
        cache.put(key(1)) { it.writeBytes(ByteArray(3)) }
        cache.put(key(2)) { it.writeBytes(ByteArray(3)) }
        assertFalse(cache.put(key(1)) { it.writeBytes(ByteArray(9)) })
        assertNull(cache.read(key(1)))
        assertEquals(1 to 3L, cache.stats())
    }

    @Test fun `legacy thumbnails and abandoned temporary writes are removed`() {
        val directory = temporary.newFolder()
        directory.resolve("old_1_480.jpg").writeBytes(ByteArray(3))
        directory.resolve("v2_1_0_1_300.jpg.tmp").writeBytes(ByteArray(3))
        directory.resolve(key(2) + ".jpg").writeBytes(ByteArray(3))
        val cache = ThumbnailDiskCache(directory, 10)
        assertEquals(1 to 3L, cache.stats())
        cache.clear()
        assertEquals(0 to 0L, cache.stats())
    }

    @Test fun `cache keys cannot escape the thumbnail directory`() {
        val directory = temporary.newFolder()
        val outside = requireNotNull(directory.parentFile).resolve("outside.jpg").apply { writeText("keep") }
        val cache = ThumbnailDiskCache(directory, 100)
        assertTrue(runCatching { cache.put("../outside") { it.writeText("replace") } }.isFailure)
        assertEquals("keep", outside.readText())
    }
}
