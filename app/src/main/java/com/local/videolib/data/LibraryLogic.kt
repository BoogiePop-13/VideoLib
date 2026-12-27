package com.local.videolib.data

/**
 * 纯函数形式的媒体库筛选/排序/分组逻辑。
 * 不依赖 Android 框架，便于单元测试；ViewModel 只做状态托管。
 */
object LibraryLogic {

    fun matchesQuery(name: String, query: String): Boolean {
        val text = query.trim()
        return text.isEmpty() || name.contains(text, ignoreCase = true)
    }

    fun filter(
        videos: List<VideoItem>,
        folderId: Long?,
        showHidden: Boolean,
        hiddenIds: Set<Long>,
        query: String,
    ): List<VideoItem> = videos.filter { item ->
        (folderId == null || item.bucketId == folderId) &&
            (showHidden || item.bucketId !in hiddenIds) &&
            matchesQuery(item.name, query)
    }

    fun sort(videos: List<VideoItem>, option: SortOption): List<VideoItem> = when (option) {
        SortOption.DATE_DESC -> videos.sortedByDescending { it.dateModified }
        SortOption.NAME_ASC -> videos.sortedBy { it.name.lowercase() }
        SortOption.SIZE_DESC -> videos.sortedByDescending { it.sizeBytes }
        SortOption.DURATION_DESC -> videos.sortedByDescending { it.durationMs }
    }

    fun filterAndSort(
        videos: List<VideoItem>,
        folderId: Long?,
        showHidden: Boolean,
        hiddenIds: Set<Long>,
        query: String,
        option: SortOption,
    ): List<VideoItem> = sort(filter(videos, folderId, showHidden, hiddenIds, query), option)

    fun folders(
        videos: List<VideoItem>,
        showHidden: Boolean,
        hiddenIds: Set<Long>,
        managed: List<ManagedFolder> = emptyList(),
    ): List<FolderItem> = foldersFromGroups(
        videos.groupBy { it.bucketId }, managed, if (showHidden) emptySet() else hiddenIds,
    )

    // 复用媒体库已有的分组，判断空目录时只查一次 ID，避免逐个扫描所有目录。
    internal fun foldersFromGroups(
        byFolder: Map<Long, List<VideoItem>>,
        managed: List<ManagedFolder>,
        excluded: Set<Long> = emptySet(),
    ): List<FolderItem> = buildList {
        for ((id, items) in byFolder) {
            if (id in excluded) continue
            add(FolderItem(
                id = id,
                name = items.firstOrNull { it.bucketName.isNotBlank() }?.bucketName ?: "未命名",
                count = items.size,
                cover = items.maxByOrNull { it.dateModified },
            ))
        }
        for (folder in managed) {
            if (folder.id in byFolder || folder.id in excluded) continue
            add(FolderItem(folder.id, folder.name, 0, null, folder.relativePath, folder.volumeName))
        }
        sortBy { it.name.lowercase() }
    }

    fun withManagedFolders(videos: List<VideoItem>, managed: List<ManagedFolder>): List<VideoItem> {
        val records = managed.associateBy { it.volumeName to it.relativePath.lowercase(java.util.Locale.ROOT) }
        return videos.map { video ->
            val record = records[video.volumeName to video.relativePath.lowercase(java.util.Locale.ROOT)]
            if (record == null) video else video.copy(bucketId = record.id, bucketName = record.name)
        }
    }

    fun foldersMatching(folders: List<FolderItem>, query: String): List<FolderItem> =
        folders.filter { matchesQuery(it.name, query) }
}
