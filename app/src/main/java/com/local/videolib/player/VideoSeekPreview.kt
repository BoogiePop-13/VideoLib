package com.local.videolib.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.videolib.ui.components.LibraryPillSurface
import dev.chrisbanes.haze.HazeState

@Composable
internal fun VideoSeekPreview(preview: VideoPreviewRepository, positionMs: Long, hazeState: HazeState, modifier: Modifier = Modifier) {
    val frame by preview.frame.collectAsState()
    val bucket = previewBucket(positionMs)
    LaunchedEffect(preview, bucket) { preview.request(positionMs) }
    val currentFrame = frame?.takeIf { it.timeMs == bucket && it.value != null }
        ?: preview.nearest(positionMs) ?: frame?.takeIf { it.timeMs == bucket }
    LibraryPillSurface(hazeState, ContinuousRoundedShape(18.dp), modifier.width(168.dp).height(124.dp), shadowElevation = 6.dp) {
        Column(Modifier.fillMaxSize().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(88.dp).clip(ContinuousRoundedShape(12.dp)).background(Color.Black.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                val bitmap = currentFrame?.value
                if (bitmap != null) Image(bitmap.asImageBitmap(), "进度预览", Modifier.fillMaxSize().background(Color.Black), contentScale = ContentScale.Fit)
                else Text(if (currentFrame == null) "正在读取…" else "预览不可用", color = Color.Black.copy(alpha = 0.65f), fontSize = 12.sp)
            }
            Text(if (currentFrame?.value != null) "≈ ${formatTime(currentFrame.timeMs)}" else formatTime(positionMs), color = Color.Black, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 3.dp))
        }
    }
}
