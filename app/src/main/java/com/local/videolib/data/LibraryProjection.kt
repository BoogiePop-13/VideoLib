package com.local.videolib.data

internal data class LibraryProjectionInput(
    val videos: List<VideoItem>,
    val managedFolders: List<ManagedFolder> = emptyList(),
    val showHidden: Boolean = false,
    val hiddenIds: Set<Long> = emptySet(),
    val query: String = "",
    val sort: SortOption = SortOption.DATE_DESC,
    val folderQuery: String = "",
    val insideQuery: String = "",
    val openFolderId: Long? = null,
) {
    // Input comparisons run on Main. The repository reuses the list when metadata is unchanged.
    override fun equals(other: Any?): Boolean = other is LibraryProjectionInput &&
        videos === other.videos && managedFolders == other.managedFolders &&
        showHidden == other.showHidden && hiddenIds == other.hiddenIds && query == other.query && sort == other.sort &&
        folderQuery == other.folderQuery && insideQuery == other.insideQuery && openFolderId == other.openFolderId

    override fun hashCode(): Int = arrayOf(System.identityHashCode(videos), managedFolders,
        showHidden, hiddenIds, query, sort, folderQuery, insideQuery, openFolderId).contentHashCode()
}

/** Published as one snapshot, so counts, selection IDs and grid rows always describe the same data. */
internal class LibraryProjection(
    val videos: List<VideoItem> = emptyList(),
    val videosByFolder: Map<Long, List<VideoItem>> = emptyMap(),
    val allFilteredVideos: List<VideoItem> = emptyList(),
    val filteredByFolder: Map<Long, List<VideoItem>> = emptyMap(),
    val filteredVideoIds: Set<String> = emptySet(),
    val filteredIdsByFolder: Map<Long, Set<String>> = emptyMap(),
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
    // Reuse the folder index when only a search phrase changes.
    private class Visible(val sorted: List<VideoItem>, val excluded: Set<Long>) {
        val rows = if (excluded.isEmpty()) sorted else sorted.filterNot { it.bucketId in excluded }
        val byFolder = rows.groupBy { it.bucketId }
        val ids = rows.mapTo(HashSet()) { it.uriString }
        val folderIds = byFolder.mapValues { (_, items) -> items.mapTo(HashSet()) { it.uriString } }
    }

    @Volatile private var cachedVisible: Visible? = null
    @Volatile private var cachedBase: Base? = null
    @Volatile private var cachedSort: Sorted? = null

    fun build(input: LibraryProjectionInput): LibraryProjection {
        val base = cachedBase?.takeIf { it.source === input.videos && it.managed == input.managedFolders }
            ?: run {
                val videos = if (input.managedFolders.isEmpty()) input.videos
                    else LibraryLogic.withManagedFolders(input.videos, input.managedFolders)
                val byFolder = videos.groupBy { it.bucketId }
                Base(input.videos, input.managedFolders, videos, byFolder,
                    LibraryLogic.foldersFromGroups(byFolder, input.managedFolders))
                    .also { cachedBase = it }
            }
        val sorted = cachedSort?.takeIf { it.videos === base.videos && it.option == input.sort }?.rows
            ?: sortVideos(base.videos, input.sort).also { cachedSort = Sorted(base.videos, input.sort, it) }
        val excluded = if (input.showHidden) emptySet() else input.hiddenIds
        val visible = cachedVisible?.takeIf { it.sorted === sorted && it.excluded == excluded }
            ?: Visible(sorted, excluded).also { cachedVisible = it }
        val query = input.query.trim()
        val filtered = if (query.isEmpty()) visible.rows else visible.rows.filter { LibraryLogic.matchesQuery(it.name, query) }
        val currentId = input.openFolderId
        val insideQuery = input.insideQuery.trim()
        val inside = if (currentId != null && insideQuery.isNotEmpty()) {
            visible.byFolder[currentId].orEmpty().filter { LibraryLogic.matchesQuery(it.name, insideQuery) }
        } else null
        val folders = if (input.showHidden || input.hiddenIds.isEmpty()) base.folders
            else base.folders.filter { it.id !in input.hiddenIds }
        val matchingFolders = LibraryLogic.foldersMatching(folders, input.folderQuery)
        return LibraryProjection(
            videos = base.videos,
            videosByFolder = base.byFolder,
            allFilteredVideos = filtered,
            filteredByFolder = if (inside == null || currentId == null) visible.byFolder
                else visible.byFolder + (currentId to inside),
            filteredVideoIds = if (filtered === visible.rows) visible.ids else filtered.mapTo(HashSet()) { it.uriString },
            filteredIdsByFolder = if (inside == null || currentId == null) visible.folderIds
                else visible.folderIds + (currentId to inside.mapTo(HashSet()) { it.uriString }),
            folders = folders,
            foldersById = folders.associateBy { it.id },
            filteredFolders = matchingFolders,
            filteredFolderIds = matchingFolders.mapTo(HashSet()) { it.id },
        )
    }
}
