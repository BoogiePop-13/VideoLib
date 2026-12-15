package com.local.videolib.data

data class ManagedFolder(val id: Long, val volumeName: String, val relativePath: String) {
    val name: String get() = relativePath.trimEnd('/').substringAfterLast('/')
}

object MediaPaths {
    fun folderName(input: String): String {
        val name = input.trim()
        require(name.isNotEmpty() && !name.startsWith('.') && name.length <= 100 &&
            name.none { it == '/' || it == '\\' || it.code < 32 || it in ":*?\"<>|" }) {
            "名称不能为空、以点开头或包含路径及特殊字符"
        }
        return name
    }

    fun videoName(input: String, original: String): String {
        val name = folderName(input)
        val extension = original.substringAfterLast('.', "")
        if (extension.isEmpty()) return name
        val supplied = name.substringAfterLast('.', "")
        require(supplied.isEmpty() || supplied.equals(extension, true)) { "请保留原视频扩展名 .$extension" }
        return if (supplied.isEmpty()) "$name.$extension" else name
    }

    fun path(input: String): String {
        require(!input.startsWith('/')) { "请选择公共视频目录" }
        val segments = input.trimEnd('/').split('/')
        require(segments.firstOrNull() in setOf("Movies", "DCIM", "Download", "Pictures")) { "请选择 Movies、DCIM、Download 或 Pictures 下的目录" }
        segments.forEach { require(folderName(it) == it) { "目录无效" } }
        return segments.joinToString("/", postfix = "/")
    }

    fun child(parent: String, name: String): String = path(path(parent) + folderName(name))

    fun availableName(name: String, existing: Set<String>): String {
        val taken = existing.mapTo(HashSet()) { it.lowercase(java.util.Locale.ROOT) }
        if (name.lowercase(java.util.Locale.ROOT) !in taken) return name
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        val stem = name.substring(0, dot)
        val suffix = name.substring(dot)
        var number = 1
        while ("$stem ($number)$suffix".lowercase(java.util.Locale.ROOT) in taken) number++
        return "$stem ($number)$suffix"
    }

    fun nextFolderId(used: Set<Long>, start: Long = Long.MIN_VALUE): Long {
        var id = start
        while (id in used) id++
        return id
    }
}
