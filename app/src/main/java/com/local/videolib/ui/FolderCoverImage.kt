package com.local.videolib.ui

import android.graphics.Bitmap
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

@OptIn(ExperimentalHazeApi::class)
private val CoverBlur = HazeProgressive.verticalGradient(startIntensity = 0f, endIntensity = 1f)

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
                        progressive = CoverBlur
                        inputScale = HazeInputScale.Fixed(0.5f)
                    },
            )
            Box(Modifier.matchParentSize().background(CoverShade))
        }
    }
}
