package com.local.videolib.data

data class ManagedFolder(val id: Long, val volumeName: String, val relativePath: String) {
    val name: String get() = relativePath.trimEnd('/').substringAfterLast('/')
}

object MediaPaths {
    fun folderName(input: String): String {
        val name = input.trim()
        require(name.length <= 100) { "完整名称不能超过 100 个字符" }
        require(name.isNotEmpty() && !name.startsWith('.') &&
            name.none { it == '/' || it == '\\' || it.code < 32 || it in ":*?\"<>|" }) {
            "名称不能为空、以点开头或包含路径及特殊字符"
        }
        return name
    }

    fun videoName(input: String, original: String): String {
        val name = folderName(input).trimEnd('.')
        val extension = original.substringAfterLast('.', "")
        if (extension.isEmpty()) return name
        val supplied = name.substringAfterLast('.', "")
        require(supplied.isEmpty() || supplied.equals(extension, true)) { "请保留原视频扩展名 .$extension" }
        // 表单和实际写入共用校验，补全扩展名后也必须满足长度限制。
        return if (supplied.isEmpty()) folderName("$name.$extension") else name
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
        return DestinationNames(existing).candidate(name)
    }

    fun nextFolderId(used: Set<Long>, start: Long = Long.MIN_VALUE): Long {
        var id = start
        while (id in used) id++
        return id
    }
}

/** Mutable only for the lifetime of one sequential transfer batch. */
internal class DestinationNames(existing: Set<String>) {
    private val taken = existing.mapTo(HashSet()) { it.lowercase(java.util.Locale.ROOT) }
    private val suffixes = mutableMapOf<String, Int>()

    fun record(name: String) {
        taken.add(name.lowercase(java.util.Locale.ROOT))
    }

    fun candidate(name: String): String {
        val key = name.lowercase(java.util.Locale.ROOT)
        if (key !in taken) return name
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        val stem = name.substring(0, dot)
        val extension = name.substring(dot)
        var number = suffixes[key] ?: 1
        while (true) {
            val option = "$stem ($number)$extension"
            if (option.lowercase(java.util.Locale.ROOT) !in taken) {
                suffixes[key] = number
                return option
            }
            number++
        }
    }
}
