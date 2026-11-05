package com.local.videolib.ui

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.local.videolib.data.VideoDetails
import com.local.videolib.data.readVideoDetails
import com.local.videolib.ui.components.MediaPanelDialog
import dev.chrisbanes.haze.HazeState
import java.util.Locale
import kotlinx.coroutines.CancellationException

@Composable
internal fun VideoDetailsDialog(uri: Uri, name: String, onDismiss: () -> Unit, hazeState: HazeState? = null, dark: Boolean = false) {
    val context = LocalContext.current.applicationContext
    var details by remember(uri) { mutableStateOf<VideoDetails?>(null) }
    var failed by remember(uri) { mutableStateOf(false) }
    LaunchedEffect(uri) {
        try { details = readVideoDetails(context, uri, name) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { failed = true }
    }
    val color = if (dark) Color.White else Color.Black
    MediaPanelDialog("视频详情", onDismiss, hazeState, dark) {
        val data = details
        if (failed) Text("无法读取视频信息，文件可能已失效或未获得访问权限。", color = color)
        else if (data == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("正在读取视频信息…", color = color)
        } else {
            val fields = listOf(
                "名称" to data.name,
                "完整路径 / 来源" to data.location,
                "大小" to data.sizeBytes?.let { "${Formatter.formatFileSize(context, it)}（$it 字节）" },
                "时长" to data.durationMs?.let { formatDuration(it) },
                "分辨率" to if (data.width != null && data.height != null) "${data.width} × ${data.height}" else null,
                "帧率" to data.frameRate?.let { String.format(Locale.ROOT, "%.2f fps", it) },
                "视频编码" to codecLabel(data.videoMime),
                "音频编码" to codecLabel(data.audioMime),
                "总码率" to data.bitrate?.let { String.format(Locale.ROOT, "%.2f Mbps", it / 1_000_000.0) },
            )
            SelectionContainer(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (!data.readable) Text("文件可能已失效或未获得访问权限。", color = color)
                    fields.forEach { (label, value) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.65f))
                            Text(value ?: "未知", style = MaterialTheme.typography.bodyMedium, color = color)
                        }
                    }
                }
            }
        }
    }
}

private fun codecLabel(mime: String?): String? {
    val codec = when (mime) {
        "video/avc" -> "H.264"
        "video/hevc" -> "H.265 / HEVC"
        "video/av01" -> "AV1"
        "video/x-vnd.on2.vp9" -> "VP9"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/opus" -> "Opus"
        else -> return mime
    }
    return "$codec（$mime）"
}
