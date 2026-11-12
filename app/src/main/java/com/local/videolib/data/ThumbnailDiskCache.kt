package com.local.videolib.data

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Byte-accounted LRU. The directory is scanned once, rather than after every new thumbnail. */
internal class ThumbnailDiskCache(
    private val directory: File,
    private val maxBytes: Long = 200L * 1024 * 1024,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class Entry(val file: File, val bytes: Long)
    private val entries = LinkedHashMap<String, Entry>(16, 0.75f, true)
    private val validKey = Regex("v2_[A-Za-z0-9_-]+_(300|500|720)")
    private var initialized = false
    private var totalBytes = 0L
    private var lastTouch = 0L

    init { require(maxBytes >= 0) }

    private fun initialize() {
        if (initialized && directory.isDirectory) return
        initialized = true
        entries.clear()
        totalBytes = 0
        directory.mkdirs()
        directory.listFiles().orEmpty().filter { it.isFile }.sortedBy { it.lastModified() }.forEach { file ->
            val key = file.name.removeSuffix(".jpg")
            if (file.name.endsWith(".jpg") && validKey.matches(key)) {
                entries[key] = Entry(file, file.length())
                totalBytes += file.length()
                lastTouch = maxOf(lastTouch, file.lastModified())
            } else file.delete()
        }
        trim(maxBytes)
    }

    private fun touch(file: File) {
        lastTouch = maxOf(clock(), lastTouch + 1)
        file.setLastModified(lastTouch)
    }

    @Synchronized fun read(key: String): ByteArray? {
        require(validKey.matches(key))
        initialize()
        val entry = entries[key] ?: return null
        return try { entry.file.readBytes().also { touch(entry.file) } }
        catch (_: IOException) { remove(key); null }
    }

    @Synchronized fun put(key: String, writer: (File) -> Unit): Boolean {
        require(validKey.matches(key))
        initialize()
        val file = File(directory, "$key.jpg")
        val temporary = File(directory, "$key.jpg.tmp")
        try {
            writer(temporary)
            val bytes = temporary.length()
            if (bytes <= 0 || bytes > maxBytes) { remove(key); return false }
            try { Files.move(temporary.toPath(), file.toPath(), REPLACE_EXISTING, ATOMIC_MOVE) }
            catch (_: AtomicMoveNotSupportedException) { Files.move(temporary.toPath(), file.toPath(), REPLACE_EXISTING) }
            entries.remove(key)?.let { totalBytes -= it.bytes }
            entries[key] = Entry(file, bytes)
            totalBytes += bytes
            touch(file)
            trim(maxBytes)
            return entries.containsKey(key)
        } finally { temporary.delete() }
    }

    @Synchronized fun remove(key: String) {
        require(validKey.matches(key))
        initialize()
        val entry = entries[key] ?: return
        if (entry.file.delete() || !entry.file.exists()) {
            entries.remove(key)
            totalBytes -= entry.bytes
        }
    }

    private fun trim(limit: Long) {
        val iterator = entries.iterator()
        while (totalBytes > limit && iterator.hasNext()) {
            val entry = iterator.next().value
            if (entry.file.delete() || !entry.file.exists()) { totalBytes -= entry.bytes; iterator.remove() }
        }
    }

    @Synchronized fun trimTo(limit: Long = maxBytes) {
        require(limit >= 0)
        initialize()
        trim(minOf(limit, maxBytes))
    }

    @Synchronized fun stats(): Pair<Int, Long> {
        initialize()
        val iterator = entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            if (!entry.file.exists()) { totalBytes -= entry.bytes; iterator.remove() }
        }
        return entries.size to totalBytes
    }

    @Synchronized fun clear() {
        directory.listFiles().orEmpty().filter { it.isFile }.forEach { it.delete() }
        initialized = false
        initialize()
    }
}
