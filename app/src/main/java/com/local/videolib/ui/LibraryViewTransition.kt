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
private val CoverBounds = BoundsTransform { _, _ -> librarySpring() }

/** Each pane owns its overlay so identical videos in the pager and an open folder never match. */
@Composable
internal fun LibraryViewTransition(
    viewMode: Int,
    active: Boolean,
    listCorner: Dp,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    SharedTransitionLayout(modifier.clipToBounds()) {
        val shared = this
        val transition = updateTransition(viewMode, label = "libraryView")
        val corner = transition.animateDp(
            transitionSpec = { if (active) librarySpring() else snap() },
            label = "coverCorner",
        ) { if (it == 2) listCorner else 18.dp }
        transition.AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val enter = if (active) fadeIn(librarySpring()) else EnterTransition.None
                val exit = if (active) fadeOut(librarySpring()) else ExitTransition.None
                (enter togetherWith exit).using(null)
            },
        ) { layout ->
            val captionPhase = this.transition.animateFloat(
                transitionSpec = { if (active) librarySpring() else snap() },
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

/** Keep metadata out of the covers' path, including when a transition is interrupted. */
@Composable
internal fun Modifier.libraryCaption(besideCover: Boolean = true): Modifier {
    val motion = LocalCoverTransition.current ?: return this
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    return graphicsLayer {
        // At the end of the spring a cover from the far column has cleared the first letters.
        val reveal = ((motion.captionPhase.value - 0.90f) / 0.10f).coerceIn(0f, 1f)
        alpha = reveal
        if (besideCover) {
            translationX = direction * (1f - reveal) * 16.dp.toPx()
        }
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
