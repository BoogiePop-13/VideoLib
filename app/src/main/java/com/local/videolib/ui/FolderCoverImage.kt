package com.local.videolib.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.LibraryPillHazeStyle
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private val CoverShade = Brush.verticalGradient(
    0f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.20f),
)

private const val CoverBlurStopCount = 64

// 压低渐变中段，使整张封面高度 75% 处的模糊半径约为底部的四分之一。
private val CoverBlurEasing = CubicBezierEasing(0.563f, 0f, 1f, 1f)

// Haze 只读取画笔的透明度。所有封面共用同一条缓入曲线，控制点之间连续插值。
@OptIn(ExperimentalHazeApi::class)
private val CoverBlur = HazeProgressive.Brush(
    Brush.verticalGradient(
        colors = List(CoverBlurStopCount) { index ->
            val progress = index.toFloat() / (CoverBlurStopCount - 1)
            Color.White.copy(alpha = CoverBlurEasing.transform(progress))
        },
    ),
)

/** Keep the photo and both layers together when the folder cover changes layout. */
@OptIn(ExperimentalHazeApi::class)
@Composable
internal fun FolderCoverImage(bitmap: Bitmap, description: String?, modifier: Modifier = Modifier) {
    val haze = rememberHazeState()
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    Box(modifier) {
        Image(
            image,
            contentDescription = description,
            modifier = Modifier.matchParentSize().hazeSource(haze),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.5f)) {
            Box(
                Modifier.matchParentSize()
                    .drawWithContent {
                        if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) drawContent()
                    }
                    .hazeEffect(haze, LibraryPillHazeStyle) {
                        // 仅减弱封面的渐变模糊，保留工具按钮原有的玻璃效果。
                        blurRadius = 8.dp
                        progressive = CoverBlur
                        inputScale = HazeInputScale.Fixed(0.5f)
                    },
            )
            Box(Modifier.matchParentSize().background(CoverShade))
        }
    }
}
