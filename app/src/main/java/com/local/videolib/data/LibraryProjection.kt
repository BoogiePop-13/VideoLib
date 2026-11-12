package com.local.videolib.data

internal data class LibraryProjectionInput(
    val videos: List<VideoItem>,
    val managedFolders: List<ManagedFolder> = emptyList(),
    val showHidden: Boolean = false,
    val hiddenIds: Set<Long> = emptySet(),
    val query: String = "",
    val sort: SortOption = SortOption.DATE_DESC,
) {
    // Input comparisons run on Main. The repository reuses the list when metadata is unchanged.
    override fun equals(other: Any?): Boolean = other is LibraryProjectionInput &&
        videos === other.videos && managedFolders == other.managedFolders &&
        showHidden == other.showHidden && hiddenIds == other.hiddenIds && query == other.query && sort == other.sort

    override fun hashCode(): Int = arrayOf(System.identityHashCode(videos), managedFolders,
        showHidden, hiddenIds, query, sort).contentHashCode()
}

/** Published as one snapshot, so counts, selection IDs and grid rows always describe the same data. */
internal class LibraryProjection(
    val videos: List<VideoItem> = emptyList(),
    val videosByFolder: Map<Long, List<VideoItem>> = emptyMap(),
    val allFilteredVideos: List<VideoItem> = emptyList(),
    val filteredByFolder: Map<Long, List<VideoItem>> = emptyMap(),
    val filteredVideoIds: Set<Long> = emptySet(),
    val filteredIdsByFolder: Map<Long, Set<Long>> = emptyMap(),
    val folders: List<FolderItem> = emptyList(),
    val foldersById: Map<Long, FolderItem> = emptyMap(),
    val filteredFolders: List<FolderItem> = emptyList(),
    val filteredFolderIds: Set<Long> = emptySet(),
)

/** Called on Dispatchers.Default. Search filters an existing sort instead of sorting for each key. */
internal class LibraryProjectionBuilder(
    private val sortVideos: (List<VideoItem>, SortOption) -> List<VideoItem> = LibraryLogic::sort,
) {
    private data class Base(
        val source: List<VideoItem>,
        val managed: List<ManagedFolder>,
        val videos: List<VideoItem>,
        val byFolder: Map<Long, List<VideoItem>>,
        val folders: List<FolderItem>,
    )
    private data class Sorted(val videos: List<VideoItem>, val option: SortOption, val rows: List<VideoItem>)
    @Volatile private var cachedBase: Base? = null
    @Volatile private var cachedSort: Sorted? = null

    fun build(input: LibraryProjectionInput): LibraryProjection {
        val base = cachedBase?.takeIf { it.source === input.videos && it.managed == input.managedFolders }
            ?: run {
                val videos = if (input.managedFolders.isEmpty()) input.videos
                    else LibraryLogic.withManagedFolders(input.videos, input.managedFolders)
                Base(input.videos, input.managedFolders, videos, videos.groupBy { it.bucketId },
                    LibraryLogic.folders(videos, true, emptySet(), input.managedFolders))
                    .also { cachedBase = it }
            }
        val sorted = cachedSort?.takeIf { it.videos === base.videos && it.option == input.sort }?.rows
            ?: sortVideos(base.videos, input.sort).also { cachedSort = Sorted(base.videos, input.sort, it) }
        val query = input.query.trim()
        val filtered = if (query.isEmpty() && (input.showHidden || input.hiddenIds.isEmpty())) sorted
            else sorted.filter { (input.showHidden || it.bucketId !in input.hiddenIds) &&
                LibraryLogic.matchesQuery(it.name, query) }
        val byFolder = filtered.groupBy { it.bucketId }
        val idsByFolder = byFolder.mapValues { (_, rows) -> rows.mapTo(HashSet()) { it.id } }
        val folders = if (input.showHidden || input.hiddenIds.isEmpty()) base.folders
            else base.folders.filter { it.id !in input.hiddenIds }
        val matchingFolders = LibraryLogic.foldersMatching(folders, query)
        return LibraryProjection(
            videos = base.videos,
            videosByFolder = base.byFolder,
            allFilteredVideos = filtered,
            filteredByFolder = byFolder,
            filteredVideoIds = filtered.mapTo(HashSet()) { it.id },
            filteredIdsByFolder = idsByFolder,
            folders = folders,
            foldersById = folders.associateBy { it.id },
            filteredFolders = matchingFolders,
            filteredFolderIds = matchingFolders.mapTo(HashSet()) { it.id },
        )
    }
}
