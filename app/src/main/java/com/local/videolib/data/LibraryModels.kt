package com.local.videolib.data

import android.net.Uri

data class FolderItem(
    val id: Long,
    val name: String,
    val count: Int,
    val cover: VideoItem?,
    val relativePath: String = cover?.relativePath.orEmpty(),
    val volumeName: String = cover?.volumeName ?: "external_primary",
)

enum class SortOption(val label: String) {
    DATE_DESC("最近修改"),
    NAME_ASC("名称"),
    SIZE_DESC("大小"),
    DURATION_DESC("时长"),
}
