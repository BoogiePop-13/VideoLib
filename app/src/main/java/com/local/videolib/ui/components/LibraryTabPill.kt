package com.local.videolib.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.videolib.ui.theme.VideoLibTheme

/** The library's two tabs share the enclosing floating glass surface. */
@Composable
internal fun LibraryTabPill(
    pager: PagerState,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val selectedTint = glassAccent()
    val selected by remember(pager) { derivedStateOf { pager.targetPage } }
    Box(modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.width(232.dp).height(56.dp).padding(6.dp)) {
            val itemWidth = (maxWidth - 4.dp) / 2
            Box(Modifier.offset {
                // Read animation progress only during placement, alongside the pager's own motion.
                val progress = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                IntOffset(((itemWidth + 4.dp) * progress).roundToPx(), 0)
            }
                .width(itemWidth).fillMaxHeight().testTag("library-tab-indicator")
                .clip(ContinuousRoundedShape(22.dp)).background(LibraryPillSelectionColor))
            Row(Modifier.fillMaxSize().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("视频", "文件夹").forEachIndexed { page, label ->
                    val active = selected == page
                    val tint by animateGrayColor(if (active) selectedTint else Color.Black)
                    Box(Modifier.width(itemWidth).fillMaxHeight().testTag("library-tab-$page")
                        .clip(ContinuousRoundedShape(22.dp))
                        .selectable(active, enabled = enabled, role = Role.Tab, interactionSource = null, indication = null,
                            onClick = { onSelect(page) }),
                        contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 15.sp, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

@Preview(name = "浅色", uiMode = Configuration.UI_MODE_NIGHT_NO, widthDp = 412, heightDp = 80)
@Preview(name = "纯黑", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 412, heightDp = 80)
@Composable
private fun LibraryTabPillPreview() {
    VideoLibTheme {
        LibraryTabPill(rememberPagerState { 2 }, onSelect = {})
    }
}
