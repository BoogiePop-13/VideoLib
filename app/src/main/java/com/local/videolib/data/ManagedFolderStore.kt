package com.local.videolib.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Empty library folders are records, not placeholder media or whole-directory SAF grants. */
class ManagedFolderStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("managed_folders", Context.MODE_PRIVATE)

    fun load(): List<ManagedFolder> = runCatching {
        val array = JSONArray(prefs.getString("folders", "[]"))
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            ManagedFolder(item.getLong("id"), item.getString("volume"), MediaPaths.path(item.getString("path")))
        }.distinctBy { it.volumeName to it.relativePath.lowercase(java.util.Locale.ROOT) }
    }.getOrDefault(emptyList())

    private val hidden = HiddenFolderStore(context)

    fun add(volume: String, path: String, usedIds: Set<Long>): ManagedFolder {
        val normalized = MediaPaths.path(path)
        val folders = load()
        folders.firstOrNull { it.volumeName == volume && it.relativePath.equals(normalized, true) }?.let { return it }
        // Keep the next identifier across removals. Old installs may already have orphaned hidden IDs.
        val next = prefs.getLong("nextFolderId", Long.MIN_VALUE)
        val id = MediaPaths.nextFolderId(usedIds + folders.map { it.id } + hidden.load(), next)
        val folder = ManagedFolder(id, volume, normalized)
        save(folders + folder, id + 1)
        return folder
    }

    fun remove(ids: Set<Long>) {
        val folders = load()
        val removed = folders.map { it.id }.filterTo(HashSet()) { it in ids }
        if (removed.isEmpty()) return
        save(folders.filterNot { it.id in removed })
        hidden.update { it - removed }
    }

    /** Reconcile only destinations that actually received files (or an explicit empty folder). */
    internal fun recordTransfer(
        sourceId: Long, volume: String, path: String, usedIds: Set<Long>, sourceVacated: Boolean,
    ): ManagedFolder {
        val folders = load()
        val normalized = MediaPaths.path(path)
        val source = folders.find { it.id == sourceId }
        val target = folders.find { it.volumeName == volume && it.relativePath.equals(normalized, true) }
        if (sourceVacated && source != null && target == null) {
            val moved = source.copy(volumeName = volume, relativePath = normalized)
            save(folders.map { if (it.id == sourceId) moved else it })
            return moved
        }
        val destination = target ?: add(volume, normalized, usedIds)
        if (destination.id == sourceId) return destination
        hidden.update { current -> if (sourceId in current) current + destination.id else current }
        if (sourceVacated) {
            if (source != null) remove(setOf(sourceId))
            else hidden.update { it - sourceId }
        }
        return destination
    }

    private fun save(folders: List<ManagedFolder>, nextId: Long? = null) {
        val array = JSONArray()
        folders.forEach { folder ->
            array.put(JSONObject().put("id", folder.id).put("volume", folder.volumeName).put("path", folder.relativePath))
        }
        val editor = prefs.edit().putString("folders", array.toString())
        if (nextId != null) editor.putLong("nextFolderId", nextId)
        check(editor.commit()) { "无法保存文件夹" }
    }
}
