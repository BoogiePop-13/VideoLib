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

    fun add(volume: String, path: String, usedIds: Set<Long>): ManagedFolder {
        val normalized = MediaPaths.path(path)
        val folders = load()
        folders.firstOrNull { it.volumeName == volume && it.relativePath.equals(normalized, true) }?.let { return it }
        val folder = ManagedFolder(MediaPaths.nextFolderId(usedIds + folders.map { it.id }), volume, normalized)
        save(folders + folder)
        return folder
    }

    fun remove(ids: Set<Long>) = save(load().filter { it.id !in ids })

    private fun save(folders: List<ManagedFolder>) {
        val array = JSONArray()
        folders.forEach { folder ->
            array.put(JSONObject().put("id", folder.id).put("volume", folder.volumeName).put("path", folder.relativePath))
        }
        check(prefs.edit().putString("folders", array.toString()).commit()) { "无法保存文件夹" }
    }
}
