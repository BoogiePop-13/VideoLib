package com.local.videolib.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

private val MenuCornerRadius = 22.dp
private val MenuContentInset = 8.dp

@Composable
internal fun LibraryDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    offset: DpOffset = DpOffset(4.dp, 14.dp),
    hazeState: HazeState? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    border: BorderStroke? = null,
    shadowElevation: Dp = 10.dp,
    aboveAnchor: Boolean = false,
    anchorTopPx: Int? = null,
    morphState: PillMenuMorphState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (morphState != null && hazeState != null) {
        PillMenuMorphPopup(morphState, expanded, onDismissRequest, hazeState, aboveAnchor, shadowElevation, content)
        return
    }
    val shape = ContinuousRoundedShape(MenuCornerRadius)
    val background = if (hazeState != null) {
        // Material3 的 modifier 包含完整菜单内容；前景绘制在 Haze 模糊之后。
        Modifier
            .clip(shape)
            .hazeEffect(state = hazeState, style = LibraryPillHazeStyle)
            .background(LibraryPillBackgroundColor)
    } else {
        Modifier
    }
    if (aboveAnchor) {
        val expandedState = remember { MutableTransitionState(false) }
        expandedState.targetState = expanded
        if (expandedState.currentState || expandedState.targetState) {
            val density = LocalDensity.current
            val positionProvider = remember(density) {
                with(density) { AbovePillMenuPositionProvider(12.dp.roundToPx(), 8.dp.roundToPx()) }
            }
            val safeTop = WindowInsets.safeDrawing.getTop(density)
            val limit = anchorTopPx?.let { top ->
                with(density) { positionProvider.availableHeight(top, safeTop).toDp() }
            } ?: Dp.Unspecified
            @Suppress("DEPRECATION")
            val transition = updateTransition(expandedState, label = "EditMenu")
            val scale by transition.animateFloat(transitionSpec = { tween(180) }, label = "scale") { if (it) 1f else 0.8f }
            val alpha by transition.animateFloat(transitionSpec = { tween(120) }, label = "alpha") { if (it) 1f else 0f }
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = onDismissRequest,
                properties = PopupProperties(focusable = expanded),
            ) {
                Surface(
                    modifier = Modifier.heightIn(max = limit).graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                        transformOrigin = TransformOrigin(if (rtl) 0f else 1f, 1f)
                    },
                    shape = shape,
                    color = if (hazeState != null) Color.Transparent else containerColor,
                    tonalElevation = 0.dp,
                    shadowElevation = shadowElevation,
                    border = border,
                ) {
                    Column(
                        modifier = background.padding(vertical = MenuContentInset)
                            .width(IntrinsicSize.Max).verticalScroll(rememberScrollState()),
                        content = content,
                    )
                }
            }
        }
    } else DropdownMenu(
        modifier = background,
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        shape = shape,
        containerColor = if (hazeState != null) Color.Transparent else containerColor,
        tonalElevation = 0.dp,
        shadowElevation = shadowElevation,
        border = border,
        content = content,
    )
}

@Composable
internal fun LibraryDropdownMenuItem(
    text: String,
    selected: Boolean = false,
    pillStyle: Boolean = false,
    enabled: Boolean = true,
    contentColor: Color = Color.Unspecified,
    horizontalPadding: Dp = 18.dp,
    waitForMenuClose: Boolean = true,
    onClick: () -> Unit,
) {
    val actionDispatcher = LocalPillMenuAction.current
    val inputEnabled = LocalPillMenuInputEnabled.current
    val interactions = remember { MutableInteractionSource() }
    val selectionColor = animateGrayColor(
        LibraryPillSelectionColor.copy(alpha = if (pillStyle && selected) LibraryPillSelectionColor.alpha else 0f),
    )
    val textColor by animateGrayColor(when {
        contentColor != Color.Unspecified -> contentColor
        selected -> glassAccent().copy(alpha = if (enabled) 1f else 0.3f)
        pillStyle -> Color.Black.copy(alpha = if (enabled) 1f else 0.3f)
        else -> MaterialTheme.colorScheme.onSurface
    })
    val feedbackColor = if (pillStyle) Color.Black else MaterialTheme.colorScheme.onSurface
    DropdownMenuItem(
        enabled = enabled && inputEnabled,
        interactionSource = interactions,
        modifier = Modifier.height(44.dp)
            .indication(interactions, GrayIndication(
                color = feedbackColor,
                shape = ContinuousRoundedShape(MenuCornerRadius - MenuContentInset),
                horizontalInset = MenuContentInset,
            ))
            .drawWithCache {
                val inset = MenuContentInset.toPx()
                val selectionPath = continuousRoundedPath(
                    Rect(inset, 0f, size.width - inset, size.height),
                    (MenuCornerRadius - MenuContentInset).toPx(),
                )
                onDrawBehind {
                    val color = selectionColor.value
                    if (color.alpha > 0f) drawPath(selectionPath, color)
                }
            },
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        text = {
            Text(
                text = text,
                color = textColor,
            )
        },
        onClick = { if (actionDispatcher != null && waitForMenuClose) actionDispatcher(onClick) else onClick() },
    )
}
