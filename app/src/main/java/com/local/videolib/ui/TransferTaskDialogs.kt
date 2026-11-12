package com.local.videolib.ui

import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import com.local.videolib.ui.components.GrayTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.videolib.ui.components.MediaPanelDialog
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

@Composable
internal fun TransferTaskDialogs(manager: MediaManagementViewModel, hazeState: HazeState) {
    val task = manager.transferTask ?: return
    val progress by task.progress.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val verb = if (task.copy) "复制" else "移动"
    if (manager.busy) MediaPanelDialog(if (progress.cancelling) "正在取消$verb" else "正在$verb", null, hazeState) {
        Text(progress.currentName, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val fraction = progress.fraction
        if (fraction == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else {
            Text("${(fraction * 100).roundToInt()}%", style = MaterialTheme.typography.headlineSmall)
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        }
        Text("${progress.currentIndex} / ${progress.totalCount} · 已完成 ${progress.completedCount} · 失败 ${progress.failedCount}", style = MaterialTheme.typography.bodySmall)
        if (task.copy) Text("已复制 ${Formatter.formatFileSize(context, progress.bytesProcessed)} / ${Formatter.formatFileSize(context, progress.totalBytes)}", style = MaterialTheme.typography.bodySmall)
        Text("取消后，已经完成的项目会保留。", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = manager::cancelTransfer, enabled = !progress.cancelling) { Text(if (progress.cancelling) "正在取消…" else "取消操作") }
        }
    }
    manager.transferReport?.let { result ->
        MediaPanelDialog(if (result.cancelled) "$verb 已取消" else "$verb 部分完成", manager::dismissTransferReport, hazeState) {
            Text("已完成 ${result.completed.size} 个，失败 ${result.failures.size} 个，未处理 ${result.pendingCount} 个")
            if (result.failures.isNotEmpty()) LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 240.dp)) {
                items(result.failures, key = { it.entry.video.uriString }) { failure ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(failure.entry.video.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(failure.reason, style = MaterialTheme.typography.bodySmall, color = Color.Black.copy(alpha = 0.7f))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = manager::dismissTransferReport) { Text("关闭") }
                if (result.retryEntries.isNotEmpty()) TextButton(onClick = manager::retryTransfer) { Text("重试未完成") }
            }
        }
    }
}
