package com.local.videolib.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import java.io.File
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class VideoItem(
    val id: Long,
    val uriString: String,
    val name: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val bucketId: Long,
    val bucketName: String,
    val dateModified: Long,
    val relativePath: String = "",
    val volumeName: String = "external_primary",
    val mimeType: String = "video/mp4",
    val expiresAtSeconds: Long? = null,
    val dateTaken: Long = 0L,
    val dateAdded: Long = 0L,
) {
    /** 真正需要 Uri 时才解析，数据层保持纯 Kotlin，便于单元测试 */
    val uri: Uri get() = Uri.parse(uriString)
}

class VideoRepository private constructor(private val context: Context) {

    // 一级缓存：内存，按可用堆的 1/8 自动伸缩（16MB ~ 96MB），按 KB 计
    private val thumbCache = object : LruCache<String, Bitmap>(memoryCacheKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    companion object {
        // 私有构造器仅由下方工厂传入 applicationContext，不保存 Activity。
        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: VideoRepository? = null

        fun getInstance(context: Context): VideoRepository =
            instance ?: synchronized(this) {
                instance ?: VideoRepository(context.applicationContext).also { instance = it }
            }

        private val thumbnailBuckets = intArrayOf(300, 500, 720)

        private fun memoryCacheKb(): Int {
            val heapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
            return (heapKb / 8).coerceIn(16 * 1024, 96 * 1024)
        }
    }

    private val thumbnailRequests = SingleFlight<String, Bitmap?>(
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
    )
    private val decodePermits = Semaphore(2)

    @Volatile
    private var cacheGeneration = 0L

    private val thumbDir: File by lazy {
        File(context.cacheDir, "thumbs").apply { if (!exists()) mkdirs() }
    }

    private val diskLock = Mutex()
    private val diskCache by lazy { ThumbnailDiskCache(thumbDir) }

    private val library = MediaLibrarySnapshot(object : MediaLibrarySource {
        override suspend fun volumes(): Set<String> = MediaStore.getExternalVolumeNames(context)

        override suspend fun stamp(volume: String): MediaLibraryStamp? = try {
            MediaLibraryStamp(MediaStore.getVersion(context, volume), MediaStore.getGeneration(context, volume))
        } catch (_: UnsupportedOperationException) { null }
          catch (_: IllegalArgumentException) { null }

        override suspend fun videos(volume: String, afterGeneration: Long?, ids: Set<Long>?) =
            queryVideos(volume, afterGeneration = afterGeneration, ids = ids)

        override suspend fun ids(volume: String): Set<Long> {
            val ids = HashSet<Long>()
            val coroutine = currentCoroutineContext()
            val cursor = context.contentResolver.query(
                MediaStore.Video.Media.getContentUri(volume),
                arrayOf(MediaStore.Video.Media._ID), videoQueryArguments(), null,
            ) ?: throw IOException("MediaStore did not return video IDs")
            cursor.use {
                while (it.moveToNext()) { coroutine.ensureActive(); ids += it.getLong(0) }
            }
            return ids
        }
    })

    // https://developer.android.com/reference/android/provider/MediaStore#QUERY_ARG_MATCH_TRASHED
    suspend fun loadVideos(trashed: Boolean = false): List<VideoItem> = withContext(Dispatchers.IO) {
        if (trashed) queryVideos(MediaStore.VOLUME_EXTERNAL, trashed = true) else library.refresh()
    }

    private fun videoQueryArguments(
        trashed: Boolean = false,
        afterGeneration: Long? = null,
        ids: Set<Long>? = null,
        sortByDate: Boolean = false,
    ) = android.os.Bundle().apply {
        putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, if (trashed) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE)
        putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
        val clauses = ArrayList<String>()
        val values = ArrayList<String>()
        if (afterGeneration != null) {
            clauses += "${MediaStore.MediaColumns.GENERATION_MODIFIED} > ?"
            values += afterGeneration.toString()
        }
        if (ids != null) {
            require(ids.isNotEmpty() && ids.size <= 500)
            clauses += "${MediaStore.Video.Media._ID} IN (${ids.joinToString(",") { "?" }})"
            values += ids.map { it.toString() }
        }
        if (clauses.isNotEmpty()) {
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, clauses.joinToString(" AND "))
            putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, values.toTypedArray())
        }
        if (sortByDate) {
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${MediaStore.Video.Media.DATE_MODIFIED} DESC")
        }
    }

    private suspend fun queryVideos(
        volume: String,
        trashed: Boolean = false,
        afterGeneration: Long? = null,
        ids: Set<Long>? = null,
    ): List<VideoItem> {
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DATE_TAKEN,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_EXPIRES,
        )
        val items = ArrayList<VideoItem>()
        val coroutine = currentCoroutineContext()
        val result = context.contentResolver.query(
            MediaStore.Video.Media.getContentUri(volume), projection,
            videoQueryArguments(trashed, afterGeneration, ids, sortByDate = trashed), null,
        ) ?: throw IOException("MediaStore did not return video metadata")
        result.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameCol =
                cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val takenCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_TAKEN)
            val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
            val pathCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            val volumeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.VOLUME_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val expiresCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_EXPIRES)

            while (cursor.moveToNext()) {
                coroutine.ensureActive()
                val id = cursor.getLong(idCol)
                val itemVolume = cursor.getString(volumeCol) ?: MediaStore.VOLUME_EXTERNAL_PRIMARY
                items += VideoItem(
                    id = id,
                    uriString = android.content.ContentUris.withAppendedId(
                        MediaStore.Video.Media.getContentUri(itemVolume),
                        id,
                    ).toString(),
                    name = cursor.getString(nameCol) ?: "",
                    durationMs = cursor.getLong(durationCol),
                    sizeBytes = cursor.getLong(sizeCol),
                    bucketId = cursor.getLong(bucketIdCol),
                    bucketName = cursor.getString(bucketNameCol) ?: "",
                    dateModified = cursor.getLong(dateCol) * 1000L,
                    relativePath = cursor.getString(pathCol).orEmpty(),
                    volumeName = itemVolume,
                    mimeType = cursor.getString(mimeCol) ?: "video/mp4",
                    expiresAtSeconds = if (cursor.isNull(expiresCol)) null else cursor.getLong(expiresCol),
                    dateTaken = if (takenCol >= 0) cursor.getLong(takenCol) else 0L,
                    dateAdded = if (addedCol >= 0) cursor.getLong(addedCol) * 1000L else 0L,
                )
            }
        }
        return items
    }

    /** Reuse a displayed cover while a different size loads. Only consult the in-memory cache. */
    internal fun cachedThumbnail(item: VideoItem, sizePx: Int): Bitmap? =
        cachedThumbnailForBucket(item, bucketOf(sizePx), allowSmaller = true)

    private fun cachedThumbnailForBucket(item: VideoItem, requested: Int, allowSmaller: Boolean): Bitmap? {
        thumbCache.get(thumbnailKey(item, requested))?.let { return it }
        for (index in thumbnailBuckets.indices.reversed()) {
            val bucket = thumbnailBuckets[index]
            if (bucket != requested && (allowSmaller || bucket > requested)) {
                thumbCache.get(thumbnailKey(item, bucket))?.let { return it }
            }
        }
        return null
    }

    /**
     * 三级取图：内存 → 磁盘 → MediaStore 解码（失败再尝试 MediaMetadataRetriever 抽帧）。
     * 同一 key 的并发请求合并为一 次解码。
     */
    suspend fun thumbnail(item: VideoItem, sizePx: Int = 480): Bitmap? {
        val bucket = bucketOf(sizePx)
        val key = thumbnailKey(item, bucket)
        val generation = cacheGeneration

        cachedThumbnailForBucket(item, bucket, allowSmaller = false)?.let { return it }

        return thumbnailRequests.getOrLoad("$generation:$key") {
            decodePermits.withPermit {
                cachedThumbnailForBucket(item, bucket, allowSmaller = false)
                    ?: loadThumbnail(item, bucket, key, generation)
            }
        }
    }

    private suspend fun loadThumbnail(
        item: VideoItem,
        sizePx: Int,
        key: String,
        generation: Long,
    ): Bitmap? {
        // 磁盘缓存
        val encoded = diskLock.withLock { diskCache.read(key) }
        val cached = encoded?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
        currentCoroutineContext().ensureActive()
        if (cached != null) {
            diskLock.withLock { if (generation == cacheGeneration) thumbCache.put(key, cached) }
            return cached
        }
        if (encoded != null) diskLock.withLock { if (generation == cacheGeneration) diskCache.remove(key) }

        // MediaStore 缩略图
        var bitmap = runCatching {
            context.contentResolver.loadThumbnail(item.uri, Size(sizePx, sizePx), null)
        }.getOrNull()

        // 兜底：抽第一帧
        if (bitmap == null) {
            bitmap = runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, item.uri)
                    // API 27+ 直接抽缩略帧，避免先分配完整 4K 位图再缩小。
                    // https://developer.android.com/reference/android/media/MediaMetadataRetriever#getScaledFrameAtTime(long,int,int,int)
                    retriever.getScaledFrameAtTime(
                        0L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        sizePx,
                        sizePx,
                    )
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
        }

        if (bitmap == null) return null

        currentCoroutineContext().ensureActive()
        writeDisk(key, bitmap, generation)
        return bitmap
    }

    private suspend fun writeDisk(key: String, bitmap: Bitmap, generation: Long) {
        if (generation != cacheGeneration) return
        val encoded = runCatching {
            ByteArrayOutputStream().use { out ->
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)) out.toByteArray() else null
            }
        }.getOrNull()
        currentCoroutineContext().ensureActive()
        diskLock.withLock {
            // 清缓存之前启动的解码仍可交付画面，但不能把旧结果重新写回缓存。
            if (generation != cacheGeneration) return@withLock
            thumbCache.put(key, bitmap)
            if (encoded != null) runCatching { diskCache.put(key) { it.writeBytes(encoded) } }
        }
    }

    /**
     * 缩略图尺寸分档：请求尺寸归并到最近的档位，解码与磁盘缓存都按档位走。
     * 档位从 4 个收敛到 3 个，同一视频在不同视图下命中同一份缓存。
     */
    private fun bucketOf(sizePx: Int): Int =
        thumbnailBuckets.firstOrNull { it >= sizePx } ?: thumbnailBuckets.last()

    /** 缩略图缓存统计：文件数 + 总字节，设置页展示用 */
    suspend fun thumbCacheStats(): Pair<Int, Long> = withContext(Dispatchers.IO) {
        diskLock.withLock {
            diskCache.stats()
        }
    }

    /** 清空缩略图缓存（内存 + 磁盘） */
    suspend fun clearThumbnailCache() = withContext(Dispatchers.IO) {
        diskLock.withLock {
            cacheGeneration++
            thumbCache.evictAll()
            runCatching { diskCache.clear() }
        }
    }

    /** Explicit maintenance uses the same byte-accounted cache as every thumbnail write. */
    suspend fun trimDiskCache(maxBytes: Long = 200L * 1024 * 1024) = withContext(Dispatchers.IO) {
        diskLock.withLock {
            runCatching { diskCache.trimTo(maxBytes) }
        }
    }
}
