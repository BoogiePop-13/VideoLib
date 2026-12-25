package com.local.videolib.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import com.local.videolib.data.VideoItem
import kotlin.math.roundToInt

internal data class FolderPage(
    val id: Long,
    val name: String,
    val videos: List<VideoItem>,
    val cover: VideoItem?,
    val dateGroups: VideoDateGroups?,
    val titleExpanded: MutableState<Boolean>,
)

/** Slide the entire native header, Compose content and floating controls as one page. */
@Composable
internal fun LibraryFolderTransition(
    folder: FolderPage?,
    canvas: Color,
    content: @Composable (page: FolderPage?, active: Boolean) -> Unit,
) {
    val open = folder != null
    val progress by animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = LibraryTabSwitchSpec,
        label = "folderPageSlide",
    )
    val homeVisible by remember { derivedStateOf { progress < 1f } }
    val detailVisible by remember { derivedStateOf { progress > 0f } }

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(canvas)) {
        val width = constraints.maxWidth
        // Read progress only at placement. A common pixel boundary avoids gaps on reversal.
        fun pageModifier(detail: Boolean): Modifier = Modifier
            .fillMaxSize()
            .absoluteOffset {
                val distance = (progress * width).roundToInt()
                IntOffset(if (detail) width - distance else -distance, 0)
            }
            .clipToBounds()
            .then(if (detail == open) Modifier else Modifier.outgoingPage())

        if (!open || homeVisible) {
            Box(pageModifier(detail = false)) { content(null, !open) }
        }
        if (open || detailVisible) {
            // closeFolder() immediately changes the model's video list. Keep the outgoing
            // folder's title and rows together until the last pixel has left the viewport.
            var lastFolder by remember { mutableStateOf(folder) }
            if (folder != null) SideEffect { lastFolder = folder }
            val page = folder ?: lastFolder
            if (page != null) Box(pageModifier(detail = true)) { content(page, open) }
        }
    }
}

private fun Modifier.outgoingPage(): Modifier = clearAndSetSemantics { }
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }
