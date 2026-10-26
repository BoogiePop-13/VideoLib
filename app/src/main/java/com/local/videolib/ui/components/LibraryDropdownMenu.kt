package com.local.videolib.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(MenuCornerRadius)
    val background = if (hazeState != null) {
        // Material3 的 modifier 包含完整菜单内容；前景绘制在 Haze 模糊之后。
        Modifier
            .clip(shape)
            .hazeEffect(state = hazeState, style = LibraryPillHazeStyle)
            .background(LibraryPillBackgroundColor)
    } else {
        Modifier
    }
    DropdownMenu(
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
    contentColor: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        modifier = Modifier.height(44.dp).then(
            if (pillStyle && selected) {
                Modifier.drawBehind {
                    // 与菜单上下 8dp 留白等距内缩，内外圆角保持同心。
                    val inset = MenuContentInset.toPx()
                    val radius = (MenuCornerRadius - MenuContentInset).toPx()
                    drawRoundRect(
                        color = LibraryPillSelectionColor,
                        topLeft = Offset(inset, 0f),
                        size = Size(size.width - inset * 2, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            } else {
                Modifier
            },
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        text = {
            Text(
                text = text,
                color = when {
                    contentColor != Color.Unspecified -> contentColor
                    pillStyle -> Color.Black
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        },
        onClick = onClick,
    )
}
