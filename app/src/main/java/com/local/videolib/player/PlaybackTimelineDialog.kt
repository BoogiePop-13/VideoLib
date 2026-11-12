package com.local.videolib.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.local.videolib.ui.components.ContinuousPillShape
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import com.local.videolib.ui.components.GrayIconButton as IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.LibraryDropdownMenu
import com.local.videolib.ui.components.LibraryDropdownMenuItem
import com.local.videolib.ui.components.LibraryPillSelectionColor
import com.local.videolib.ui.components.animateGrayColor
import com.local.videolib.ui.components.MediaPanelDialog
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.components.rememberPillMenuMorphState
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PlaybackTimelineDialog(
    mediaKey: String,
    durationMs: Long,
    positionMs: Long,
    seekable: Boolean,
    currentPosition: () -> Long,
    memory: PlaybackMemoryStore,
    hazeState: HazeState,
    chapters: List<VideoChapter>,
    loadingChapters: Boolean,
    marks: List<VideoBookmark>,
    loadingMarks: Boolean,
    onBookmarksChanged: (List<VideoBookmark>) -> Unit,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf<String?>(null) }

    fun save(successText: String? = null, change: () -> List<VideoBookmark>) {
        if (saving) return
        scope.launch {
            saving = true
            error = null
            status = null
            try {
                onBookmarksChanged(withContext(Dispatchers.IO) { change() })
                editing = null
                status = successText
            } catch (cancelled: CancellationException) { throw cancelled }
              catch (_: Exception) { error = "标记保存失败，请重试" }
            finally { saving = false }
        }
    }

    val visibleMarks = visibleBookmarks(marks, durationMs)
    val visibleChapters = chapters.filter { durationMs <= 0 || it.positionMs < durationMs }
    val currentChapter = visibleChapters.lastOrNull { it.positionMs <= positionMs }
    val currentMark = visibleMarks.lastOrNull { it.positionMs <= positionMs }
    val canAdd = seekable && durationMs > 0 && mediaKey.isNotBlank() && !loadingMarks && !saving && marks.size < 2000
    val addMarkColor by animateGrayColor(Color.Black.copy(alpha = if (canAdd) 1f else 0.4f))

    MediaPanelDialog("章节与标记", onDismiss, hazeState) {
        Surface(Modifier.fillMaxWidth().clip(ContinuousPillShape).clickable(enabled = canAdd) {
            val position = currentPosition().coerceIn(0, durationMs)
            val message = if (marks.any { it.positionMs / 1000 == position / 1000 }) "该位置已有标记" else "已添加标记"
            save(message) { memory.add(mediaKey, position) }
        }, shape = ContinuousPillShape, color = LibraryPillSelectionColor) {
            Text("在 ${formatTime(positionMs)} 添加标记", color = addMarkColor,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp))
        }
        if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
        if (status != null) Text(status.orEmpty(), color = Color.Black.copy(alpha = 0.65f))
        if (!seekable) Text("当前视频暂不支持跳转", color = Color.Black.copy(alpha = 0.6f))
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item("chapter_header") { TimelineHeading("视频章节") }
            if (loadingChapters) item("chapter_loading") {
                Text("正在读取章节…", color = Color.Black.copy(alpha = 0.6f), modifier = Modifier.padding(12.dp))
            } else if (visibleChapters.isEmpty()) item("chapter_empty") {
                Text("没有可读取的内嵌章节，可以添加自己的标记。", color = Color.Black.copy(alpha = 0.6f), modifier = Modifier.padding(12.dp))
            }
            items(visibleChapters, key = { "chapter:${it.positionMs}" }) { chapter ->
                TimelineRow(chapter.title, chapter.positionMs, chapter == currentChapter, seekable, { onSeek(chapter.positionMs) })
            }
            item("bookmark_header") { TimelineHeading("我的标记") }
            if (loadingMarks) item("marks_loading") { Text("正在读取标记…", color = Color.Black.copy(alpha = 0.6f)) }
            else if (visibleMarks.isEmpty()) item("marks_empty") {
                Text("在想记住的位置添加标记，下次可直接跳转。", color = Color.Black.copy(alpha = 0.6f), modifier = Modifier.padding(12.dp))
            }
            items(visibleMarks, key = { "mark:${it.id}" }) { mark ->
                if (editing == mark.id) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(editTitle, { editTitle = it.take(200) }, singleLine = true,
                            label = { Text("标记名称") }, modifier = Modifier.weight(1f), shape = ContinuousRoundedShape(18.dp), enabled = !saving)
                        IconButton(enabled = !saving && editTitle.isNotBlank(), onClick = { save { memory.rename(mediaKey, mark.id, editTitle) } }) {
                            Icon(Icons.Default.Check, "保存名称", tint = Color.Black)
                        }
                        IconButton(enabled = !saving, onClick = { editing = null }) { Icon(Icons.Default.Close, "取消重命名", tint = Color.Black) }
                    }
                } else TimelineRow(mark.title, mark.positionMs, mark.id == currentMark?.id, seekable, { onSeek(mark.positionMs) }) {
                    val markMenuMorph = rememberPillMenuMorphState()
                    Box {
                        LibraryPillSurface(hazeState, ContinuousPillShape, Modifier.size(40.dp), shadowElevation = 0.dp,
                            morphState = markMenuMorph, morphExpanded = menu == mark.id) {
                            IconButton(enabled = !saving, onClick = { menu = mark.id }, modifier = Modifier.fillMaxSize()) { Icon(Icons.Default.MoreVert, "标记操作", tint = Color.Black) }
                        }
                        LibraryDropdownMenu(menu == mark.id, { menu = null }, hazeState = hazeState, morphState = markMenuMorph) {
                            LibraryDropdownMenuItem("重命名", pillStyle = true) { menu = null; editing = mark.id; editTitle = mark.title }
                            LibraryDropdownMenuItem("删除标记", pillStyle = true) { menu = null; save { memory.delete(mediaKey, mark.id) } }
                        }
                    }
                }
            }
            if (marks.size >= 2000) item("limit") { Text("此视频的标记数量已达上限", color = Color.Black.copy(alpha = 0.6f)) }
        }
    }
}

@Composable
private fun TimelineHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = Color.Black.copy(alpha = 0.65f), modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp))
}

@Composable
private fun TimelineRow(title: String, position: Long, selected: Boolean, enabled: Boolean, onClick: () -> Unit, action: @Composable RowScope.() -> Unit = {}) {
    val selectionColor by animateGrayColor(LibraryPillSelectionColor.copy(alpha = if (selected) LibraryPillSelectionColor.alpha else 0f))
    val timeColor by animateGrayColor(Color.Black.copy(alpha = if (enabled) 0.65f else 0.35f))
    val titleColor by animateGrayColor(Color.Black.copy(alpha = if (enabled) 1f else 0.4f))
    Row(Modifier.fillMaxWidth().clip(ContinuousRoundedShape(20.dp))
        .background(selectionColor)
        .clickable(enabled = enabled, onClick = onClick).padding(start = 14.dp, end = 4.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(formatTime(position), style = MaterialTheme.typography.labelLarge, color = timeColor)
        Text(title, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        action()
    }
}
