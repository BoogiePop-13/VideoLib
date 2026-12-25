package com.local.videolib.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.IntState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.local.videolib.ui.theme.VideoLibTheme

private val StatusBarScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.68f),
    0.22f to Color.Transparent,
)

/** The expanded artwork shares the same measured lower edge as the list's header spacer. */
@Composable
internal fun FolderExpandedCover(
    bitmap: Bitmap?,
    title: String,
    subtitle: String,
    height: IntState,
    expansion: () -> Float,
) {
    val visible by remember(expansion) { derivedStateOf { expansion() > 0f } }
    val showCaption by remember(expansion) { derivedStateOf { expansion() > 0.55f } }
    if (!visible) return
    val fallbackColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val coverHeight = constraints.constrainHeight(height.intValue)
            val placeable = measurable.measure(constraints.copy(minHeight = coverHeight, maxHeight = coverHeight))
            layout(placeable.width, coverHeight) { placeable.placeRelative(0, 0) }
        }.clipToBounds().graphicsLayer { alpha = expansion() },
    ) {
        if (bitmap != null) {
            FolderCoverImage(bitmap, description = null, modifier = Modifier.matchParentSize())
        } else {
            Box(Modifier.matchParentSize().background(fallbackColor))
        }
        Box(Modifier.matchParentSize().background(StatusBarScrim))
        if (showCaption) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .graphicsLayer { alpha = ((expansion() - 0.55f) / 0.45f).coerceIn(0f, 1f) }
                    .padding(start = 20.dp, end = 20.dp, bottom = 22.dp)
                    .semantics(mergeDescendants = true) { heading() },
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(title, color = Color.White, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(subtitle, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 21.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun FolderCoverStatusBar(window: Window?, expansion: () -> Float) {
    val useLightIcons by remember(expansion) { derivedStateOf { expansion() >= 0.65f } }
    if (window != null && useLightIcons) {
        DisposableEffect(window) {
            val insets = WindowCompat.getInsetsController(window, window.decorView)
            val previous = insets.isAppearanceLightStatusBars
            insets.isAppearanceLightStatusBars = false
            onDispose { insets.isAppearanceLightStatusBars = previous }
        }
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 412, heightDp = 320)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 412, heightDp = 320)
@Composable
private fun FolderExpandedCoverPreview() {
    VideoLibTheme {
        val heightPx = with(LocalDensity.current) { 270.dp.roundToPx() }
        val height = remember(heightPx) { mutableIntStateOf(heightPx) }
        val demoCover = remember {
            Bitmap.createBitmap(
                intArrayOf(0xff223544.toInt(), 0xff637f84.toInt(), 0xff495c4e.toInt(), 0xff886643.toInt()),
                2, 2, Bitmap.Config.ARGB_8888,
            )
        }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            FolderExpandedCover(demoCover, "相机", "20 个视频", height) { 1f }
        }
    }
}
