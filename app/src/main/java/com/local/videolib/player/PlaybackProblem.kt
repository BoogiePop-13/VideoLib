package com.local.videolib.player

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackException
import com.local.videolib.ui.components.ContinuousPillShape
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.theme.VideoLibTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState

internal data class PlaybackProblem(val message: String, val retryable: Boolean)

internal fun playbackProblem(code: Int): PlaybackProblem = when (code) {
    PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
        PlaybackProblem("无法读取视频，请重新授权或从原应用打开", false)
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
        PlaybackProblem("找不到视频，请检查文件位置或存储设备", true)
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
        PlaybackProblem("当前播放器不支持此视频格式", false)
    else -> PlaybackProblem("视频播放中断，请重试", true)
}

@Composable
internal fun PlaybackProblemPanel(
    problem: PlaybackProblem, hazeState: HazeState, onRetry: () -> Unit, onExit: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.60f)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(problem.message, color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
        LibraryPillSurface(hazeState, ContinuousPillShape, Modifier.width(if (problem.retryable) 224.dp else 112.dp).height(48.dp)) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).height(48.dp).clickable(role = Role.Button, onClick = onExit),
                    contentAlignment = Alignment.Center) { Text("返回", color = Color.Black) }
                if (problem.retryable) {
                    Box(Modifier.weight(1f).height(48.dp).clickable(role = Role.Button, onClick = onRetry),
                        contentAlignment = Alignment.Center) { Text("重新加载", color = Color.Black) }
                }
            }
        }
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 412, heightDp = 280)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 412, heightDp = 280)
@Composable
private fun PlaybackProblemPreview() {
    VideoLibTheme {
        PlaybackProblemPanel(playbackProblem(PlaybackException.ERROR_CODE_IO_UNSPECIFIED), rememberHazeState(), {}, {})
    }
}
