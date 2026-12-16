package com.local.videolib.ui

import androidx.appcompat.R as AppCompatR
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.local.videolib.R
import com.local.videolib.data.LibrarySelection
import com.local.videolib.ui.settings.createSortChoiceDialog
import com.local.videolib.ui.components.ContinuousRoundedShape
import com.local.videolib.ui.components.GrayIconButton as IconButton
import com.local.videolib.ui.components.LibraryDropdownMenu
import com.local.videolib.ui.components.LibraryDropdownMenuItem
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.components.LibrarySelectionTools
import com.local.videolib.ui.components.glassAccent
import com.local.videolib.ui.components.headerAccent
import com.local.videolib.ui.components.rememberPillMenuMorphState
import dev.chrisbanes.haze.HazeState
import dev.oneuiproject.oneui.design.R as OneUiR

private fun viewIconRes(mode: Int) = when (mode) {
    0 -> R.drawable.ic_library_view_grid
    1 -> R.drawable.ic_library_view_columns
    else -> R.drawable.ic_library_view_list
}

// 普通态排列三个按钮，左右各留 4dp 内边距。
private val TopPillIconButton = 36.dp
private val TopPillWidth = TopPillIconButton * 3 + 8.dp
private val LibraryMoreMenuPadding = 22.dp

private enum class ToolbarPopup { More, Sort }

@Composable
internal fun LibraryToolbar(
    controller: LibraryViewModel,
    onCreateFolder: () -> Unit,
    onOpenTrash: () -> Unit,
    viewMode: Int,
    onCycleView: () -> Unit,
    searchActive: Boolean,
    onSearchToggle: () -> Unit,
    onSettings: () -> Unit,
    hazeState: HazeState,
    headerOverlap: () -> Float,
) {
    var popup by remember { mutableStateOf<ToolbarPopup?>(null) }
    val menuOpen = popup == ToolbarPopup.More
    if (popup == ToolbarPopup.Sort) {
        val context = LocalContext.current
        DisposableEffect(context, controller) {
            val dialog = createSortChoiceDialog(context, controller.sort, controller::updateSort)
            dialog.setOnDismissListener { popup = null }
            dialog.show()
            onDispose {
                dialog.setOnDismissListener(null)
                dialog.dismiss()
            }
        }
    }
    val menuMorph = rememberPillMenuMorphState()
    val height = dimensionResource(R.dimen.settings_back_diameter)

    val edit = controller.edit
    val inSelection = edit.videoSelecting || edit.folderSelecting
    val allSelected = if (edit.folderSelecting) {
        LibrarySelection.areAllSelected(edit.folderSelection, controller.filteredFolderIds)
    } else controller.allVideosSelected
    val isHome = controller.currentFolder == null
    val materialOpacity = if (isHome) headerOverlap() else 1f

    // 只有操作按钮在药丸里；两种状态使用相同尺寸，切换编辑态时右上角不会跳动
    LibraryPillSurface(
        hazeState = hazeState,
        modifier = Modifier.width(TopPillWidth).height(height),
        shape = ContinuousRoundedShape(height / 2),
        shadowElevation = if (isHome) 5.dp else 0.dp,
        morphState = menuMorph, morphExpanded = menuOpen,
        opacity = materialOpacity,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (inSelection) {
                Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            } else {
                Arrangement.Start
            },
        ) {
            if (inSelection) {
                LibrarySelectionTools(
                    allSelected,
                    {
                        if (edit.folderSelecting) edit.toggleAllFolders(controller.filteredFolderIds)
                        else controller.toggleSelectAll()
                    },
                    controller::clearSelection,
                )
            } else {
                val toolbarContext = LocalContext.current
                val toolbarAccent = headerAccent(MaterialTheme.colorScheme.primary, glassAccent(icons = true), materialOpacity)
                // Resolve the SESL drawables through the themed AppCompat widgets' public attributes.
                val closeSearchIcon = remember(toolbarContext) {
                    toolbarContext.obtainStyledAttributes(
                        null, intArrayOf(AppCompatR.attr.closeIcon), AppCompatR.attr.searchViewStyle, 0,
                    ).use { it.getResourceId(0, R.drawable.ic_lucide_close) }
                }
                val moreIcon = remember(toolbarContext) {
                    toolbarContext.obtainStyledAttributes(
                        null, intArrayOf(android.R.attr.src), AppCompatR.attr.actionOverflowButtonStyle, 0,
                    ).use { it.getResourceId(0, R.drawable.ic_lucide_more) }
                }
                IconButton(onClick = onCycleView, modifier = Modifier.size(TopPillIconButton)) {
                    Icon(
                        painter = painterResource(viewIconRes(viewMode)),
                        contentDescription = "切换视图",
                        tint = toolbarAccent,
                        modifier = Modifier.size(24.dp),
                    )
                }
                IconButton(onClick = onSearchToggle, modifier = Modifier.size(TopPillIconButton)) {
                    Icon(
                        painter = painterResource(
                            if (searchActive) closeSearchIcon else OneUiR.drawable.oui_des_ic_ab_search,
                        ),
                        contentDescription = if (searchActive) "关闭搜索" else "搜索",
                        tint = toolbarAccent,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Box {
                    IconButton(onClick = { popup = ToolbarPopup.More }, modifier = Modifier.size(TopPillIconButton)) {
                        Icon(
                            painter = painterResource(moreIcon),
                            contentDescription = "更多",
                            tint = toolbarAccent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    LibraryDropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { if (popup == ToolbarPopup.More) popup = null },
                        hazeState = hazeState,
                        morphState = menuMorph,
                    ) {
                        LibraryDropdownMenuItem(
                            text = stringResource(R.string.library_sort_action),
                            pillStyle = true,
                            horizontalPadding = LibraryMoreMenuPadding,
                            // Start the native dialog and the reverse morph in the same frame.
                            waitForMenuClose = false,
                            onClick = { popup = ToolbarPopup.Sort },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = LibraryMoreMenuPadding, vertical = 6.dp),
                        ) {
                            Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) {
                                val dash = 4.dp.toPx()
                                val gap = 4.dp.toPx()
                                val color = Color.Black.copy(alpha = 0.16f)
                                var x = 0f
                                while (x < size.width) {
                                    drawLine(
                                        color = color,
                                        start = Offset(x, 0f),
                                        end = Offset((x + dash).coerceAtMost(size.width), 0f),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                    x += dash + gap
                                }
                            }
                        }
                        LibraryDropdownMenuItem(
                            pillStyle = true,
                            text = if (controller.showHidden) "不显示隐藏文件夹" else "显示隐藏文件夹",
                            horizontalPadding = LibraryMoreMenuPadding,
                            onClick = {
                                controller.toggleShowHidden()
                                popup = null
                            },
                        )
                        LibraryDropdownMenuItem(
                            pillStyle = true,
                            text = "新建文件夹",
                            horizontalPadding = LibraryMoreMenuPadding,
                            onClick = { popup = null; onCreateFolder() },
                        )
                        LibraryDropdownMenuItem(
                            pillStyle = true,
                            text = "回收站",
                            horizontalPadding = LibraryMoreMenuPadding,
                            onClick = { popup = null; onOpenTrash() },
                        )
                        LibraryDropdownMenuItem(
                            pillStyle = true,
                            text = "设置",
                            horizontalPadding = LibraryMoreMenuPadding,
                            onClick = {
                                onSettings()
                                popup = null
                            },
                        )
                    }
                }
            }
        }
    }
}
