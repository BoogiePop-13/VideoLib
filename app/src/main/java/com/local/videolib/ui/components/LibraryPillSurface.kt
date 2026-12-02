package com.local.videolib.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect

internal val LibraryPillSelectionColor = Color.Black.copy(alpha = 0.06f)
// A 40% white base and a 65% white overlay combine to 79% opacity.
internal val LibraryPillBackgroundColor = Color.White.copy(alpha = 0.79f)
internal val LibraryPillHazeStyle = HazeStyle(
    backgroundColor = Color.Transparent,
    tint = null,
    blurRadius = 20.dp,
    noiseFactor = 0f,
)

@Composable
internal fun LibraryPillSurface(
    hazeState: HazeState,
    shape: Shape,
    modifier: Modifier = Modifier,
    shadowElevation: Dp = 10.dp,
    opacity: Float = 1f,
    morphState: PillMenuMorphState? = null,
    morphExpanded: Boolean = false,
    captureMorphContent: Boolean = true,
    backgroundColor: Color = LibraryPillBackgroundColor,
    blurOpacity: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    if (morphState != null) SideEffect {
        morphState.sourceElevation = shadowElevation
        morphState.sourceOpacity = opacity
        morphState.sourceShape = shape
        morphState.sourceBackgroundColor = backgroundColor
        morphState.sourceBlurOpacity = blurOpacity
    }
    // 阴影用颜色 alpha 同步淡出；降低 elevation 会留下突然变深的贴地阴影。
    Surface(
        modifier = (if (morphState != null) modifier.onGloballyPositioned { morphState.sourceBounds = it.boundsInWindow() }
            .graphicsLayer { alpha = if (morphState.overlayReady && (morphExpanded || morphState.popupVisible)) 0f else 1f } else modifier).shadow(
            elevation = shadowElevation,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = opacity),
            spotColor = Color.Black.copy(alpha = opacity),
        ),
        shape = shape,
        color = Color.Transparent,
        contentColor = Color.Black,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize().clip(shape)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .hazeEffect(
                        state = hazeState,
                        style = LibraryPillHazeStyle,
                    ) { alpha = opacity * blurOpacity },
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(backgroundColor.copy(alpha = backgroundColor.alpha * opacity)),
            )
            CompositionLocalProvider(LocalIndication provides GrayIndication(Color.Black)) {
                if (morphState != null && captureMorphContent) {
                    Box(Modifier.matchParentSize().capturePillMenuContent(morphState), content = content)
                } else content()
            }
        }
    }
}
