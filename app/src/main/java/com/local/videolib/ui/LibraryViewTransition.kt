package com.local.videolib.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.local.videolib.ui.components.ContinuousRoundedShape
import com.local.videolib.ui.theme.VideoLibTheme

private class CoverTransition(
    val shared: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
    val corner: State<Dp>,
    val captionPhase: State<Float>,
)

private val LocalCoverTransition = staticCompositionLocalOf<CoverTransition?> { null }

private fun <T> viewLayoutSpring() = spring<T>(dampingRatio = 0.78f, stiffness = 640f)
private val CoverBounds = BoundsTransform { _, _ -> viewLayoutSpring() }

/** Each pane owns its overlay so identical videos in the pager and an open folder never match. */
@Composable
internal fun LibraryViewTransition(
    viewMode: Int,
    active: Boolean,
    listCorner: Dp,
    modifier: Modifier = Modifier,
    gridCorner: Dp = 18.dp,
    fadeOutCaptions: Boolean = true,
    content: @Composable (Int) -> Unit,
) {
    SharedTransitionLayout(modifier.clipToBounds()) {
        val shared = this
        val transition = updateTransition(viewMode, label = "libraryView")
        val corner = transition.animateDp(
            transitionSpec = { if (active) viewLayoutSpring() else snap() },
            label = "coverCorner",
        ) { if (it == 2) listCorner else gridCorner }
        transition.AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val enter = if (active) fadeIn(viewLayoutSpring()) else EnterTransition.None
                val exit = if (active) fadeOut(viewLayoutSpring()) else ExitTransition.None
                (enter togetherWith exit).using(null)
            },
        ) { layout ->
            val captionPhase = this.transition.animateFloat(
                transitionSpec = {
                    if (active && (fadeOutCaptions || targetState == EnterExitState.Visible)) viewLayoutSpring()
                    else snap()
                },
                label = "coverCaption",
            ) { if (it == EnterExitState.Visible) 1f else 0f }
            val motion = remember(shared, this, active, corner, captionPhase) {
                if (active) CoverTransition(shared, this, corner, captionPhase) else null
            }
            CompositionLocalProvider(LocalCoverTransition provides motion) { content(layout) }
        }
    }
}

@Composable
internal fun Modifier.libraryCover(key: Any, radius: Dp): Modifier {
    val motion = LocalCoverTransition.current ?: return clip(ContinuousRoundedShape(radius))
    return with(motion.shared) {
        this@libraryCover.sharedElement(
            rememberSharedContentState(key),
            animatedVisibilityScope = motion.visibility,
            boundsTransform = CoverBounds,
        ).graphicsLayer {
            shape = ContinuousRoundedShape(motion.corner.value)
            clip = true
        }
    }
}

@Composable
internal fun Modifier.libraryFolderCaption(): Modifier {
    val motion = LocalCoverTransition.current ?: return this
    val visibility = motion.visibility.transition
    return with(motion.shared) {
        // Draw each label at its own position above the moving cover, outside the parent fade.
        this@libraryFolderCaption.renderInSharedTransitionScopeOverlay(
            zIndexInOverlay = 1f,
            renderInOverlay = { isTransitionActive || visibility.currentState != visibility.targetState },
        ).graphicsLayer {
            alpha = if (visibility.targetState == EnterExitState.Visible) {
                motion.captionPhase.value.coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }
}

/** Keep video-list metadata out of the covers' path, including when a transition is interrupted. */
@Composable
internal fun Modifier.libraryCaption(): Modifier {
    val motion = LocalCoverTransition.current ?: return this
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    return graphicsLayer {
        val reveal = ((motion.captionPhase.value - 0.90f) / (1f - 0.90f)).coerceIn(0f, 1f)
        alpha = reveal
        translationX = direction * (1f - reveal) * 16.dp.toPx()
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 240, heightDp = 140)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 240, heightDp = 140)
@Composable
private fun LibraryViewTransitionPreview() {
    VideoLibTheme {
        LibraryViewTransition(0, true, 6.dp, Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Spacer(Modifier.size(120.dp).libraryCover("preview", 18.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant))
            }
        }
    }
}
