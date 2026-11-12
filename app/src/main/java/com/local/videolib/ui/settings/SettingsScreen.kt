package com.local.videolib.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import com.local.videolib.ui.components.GrayIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.local.videolib.ui.components.GrayTextButton as TextButton
import androidx.compose.runtime.Composable
import com.local.videolib.ui.components.animateGrayColor
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.local.videolib.R
import com.local.videolib.data.SortOption

private val RowMinHeight = 56.dp
private val CardShape = ContinuousRoundedShape(28.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onBackgroundPlayback: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    var confirmClearCache by remember { mutableStateOf(false) }
    var confirmClearResume by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    val permissionText = remember { mediaAccessLabel(context) }
    val versionName = remember { appVersion(context) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),
            contentPadding = PaddingValues(
                start = 10.dp,
                end = 10.dp,
                top = 0.dp,
                bottom = 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item { SettingsHeader(onBack = onBack) }
            item {
                Section {
                    ChoiceSetting(
                        title = "视图模式",
                        subtitle = "视频页默认的排列方式",
                    ) {
                        Segmented(
                            options = listOf("三列", "两列", "列表"),
                            selected = viewModel.viewMode,
                            onSelect = viewModel::updateViewMode,
                        )
                    }
                    RowDivider()
                    ChoiceSetting(
                        title = "排序方式",
                        subtitle = "打开应用时使用的顺序",
                    ) {
                        Segmented(
                            options = listOf("最近", "名称", "大小", "时长"),
                            selected = viewModel.sort.ordinal,
                            onSelect = { index ->
                                viewModel.updateSort(SortOption.entries[index])
                            },
                        )
                    }
                    RowDivider()
                    SwitchRow(
                        title = "显示隐藏文件夹",
                        subtitle = "被隐藏的文件夹也会出现在文件夹页",
                        checked = viewModel.showHidden,
                        onCheckedChange = viewModel::updateShowHidden,
                    )
                }
            }

            item {
                Section {
                    NavigationRow(
                        title = "后台播放",
                        subtitle = if (viewModel.backgroundPlaybackEnabled) "已开启" else "已关闭",
                        checked = viewModel.backgroundPlaybackEnabled,
                        onCheckedChange = viewModel::updateBackgroundPlayback,
                        onClick = onBackgroundPlayback,
                    )
                    RowDivider()
                    SwitchRow(
                        title = "小窗播放",
                        subtitle = "未允许返回桌面后后台播放时，自动进入画中画",
                        checked = viewModel.pipEnabled,
                        onCheckedChange = viewModel::updatePipEnabled,
                    )
                    RowDivider()
                    SwitchRow(
                        title = "长按 2 倍速",
                        subtitle = "播放页长按画面临时加到 2 倍速",
                        checked = viewModel.longPressSpeed,
                        onCheckedChange = viewModel::updateLongPressSpeed,
                    )
                    RowDivider()
                    SwitchRow(
                        title = "滑动预览",
                        subtitle = "滑动调整进度时显示画面，关闭后仅显示时间",
                        checked = viewModel.seekPreviewEnabled,
                        onCheckedChange = viewModel::updateSeekPreview,
                    )
                    RowDivider()
                    ChoiceSetting(
                        title = "进度拖动",
                        subtitle = "左右滑动画面时使用，进度条不受影响",
                    ) {
                        Segmented(
                            options = listOf("标准", "精细"),
                            selected = if (viewModel.fineScrubbingEnabled) 1 else 0,
                            onSelect = { viewModel.updateFineScrubbing(it == 1) },
                        )
                    }
                    RowDivider()
                    ActionRow(
                        title = "播放进度",
                        subtitle = if (viewModel.resumeCount == 0) {
                            "暂无记录"
                        } else {
                            "已记录 ${viewModel.resumeCount} 个视频的进度"
                        },
                        action = "清除",
                        enabled = viewModel.resumeCount > 0,
                        onClick = { confirmClearResume = true },
                    )
                }
            }

            item {
                Section {
                    ActionRow(
                        title = "缩略图缓存",
                        subtitle = if (viewModel.cacheCount == 0) {
                            "暂无缓存"
                        } else {
                            "${formatBytes(viewModel.cacheBytes)} · ${viewModel.cacheCount} 张"
                        },
                        action = "清理",
                        enabled = viewModel.cacheCount > 0 && !viewModel.cacheBusy,
                        onClick = { confirmClearCache = true },
                    )
                }
            }

            item {
                Section {
                    ActionRow(
                        title = "媒体访问权限",
                        subtitle = permissionText.first,
                        action = "管理",
                        enabled = true,
                        onClick = { openAppSettings(context) },
                    )
                    RowDivider()
                    InfoRow(
                        title = "本机视频",
                        value = "${permissionText.second}",
                    )
                }
            }

            item {
                Section {
                    InfoRow(
                        title = "版本",
                        value = versionName,
                    )
                    RowDivider()
                    InfoRow(
                        title = "作者",
                        value = "白毛不吃折耳根",
                    )
                    RowDivider()
                    InfoRow(
                        title = "GitHub",
                        value = "BoogiePop-13",
                    )
                    RowDivider()
                    ActionRow(
                        title = "图标与开源许可",
                        subtitle = "图标：Lucide（ISC）",
                        action = "查看",
                        enabled = true,
                        onClick = { showLicenses = true },
                    )
                }
            }

            item {
                Text(
                    text = "视频库 · 本地自用版本，所有数据仅保存在本机",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                )
            }
        }
    }

    if (confirmClearCache) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            shape = ContinuousRoundedShape(22.dp),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onDismissRequest = { confirmClearCache = false },
            title = { Text("清理缩略图缓存？") },
            text = { Text("删除本地缓存的封面图，下次浏览会重新生成，不影响视频文件本身。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearCache = false
                    viewModel.clearThumbnailCache()
                }) { Text("清理") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCache = false }) { Text("取消") }
            },
        )
    }

    if (confirmClearResume) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            shape = ContinuousRoundedShape(22.dp),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onDismissRequest = { confirmClearResume = false },
            title = { Text("清除所有播放进度？") },
            text = { Text("清除后视频封面上的“继续播放”进度条会消失，视频文件不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearResume = false
                    viewModel.clearResumePositions()
                }) { Text("清除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearResume = false }) { Text("取消") }
            },
        )
    }

    if (showLicenses) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            shape = ContinuousRoundedShape(22.dp),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onDismissRequest = { showLicenses = false },
            title = { Text("图标与开源许可") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("图标：Lucide · ISC License", fontSize = 13.sp)
                    Text("播放器：AndroidX Media3 · Apache-2.0", fontSize = 13.sp)
                    Text("界面：Jetpack Compose · Apache-2.0", fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text("好") }
            },
        )
    }
}

@Composable
internal fun SettingsHeader(onBack: () -> Unit, title: String = "设置") {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_lucide_chevron),
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp).rotate(180f),
            )
        }
        Spacer(Modifier.width(2.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun Section(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.surface),
        content = content,
    )
}

@Composable
internal fun RowDivider() {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.5.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun ChoiceSetting(title: String, subtitle: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        if (subtitle != null) {
            Text(subtitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val titleColor by animateGrayColor(MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f))
    val subtitleColor by animateGrayColor(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f))
    Row(
        modifier = Modifier.fillMaxWidth()
            .toggleable(value = checked, interactionSource = null, indication = null, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = if (subtitle == null) RowMinHeight else 76.dp)
            .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = titleColor)
            if (subtitle != null) {
                Text(
                    subtitle, fontSize = 14.sp,
                    color = subtitleColor,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        SettingsSwitch(checked, enabled)
    }
}

@Composable
private fun NavigationRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f).clickable(onClick = onClick)
                .heightIn(min = 76.dp).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
        Box(Modifier.width(0.5.dp).height(22.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Box(
            Modifier.padding(start = 4.dp, end = 12.dp)
                .toggleable(value = checked, interactionSource = null, indication = null, role = Role.Switch, onValueChange = onCheckedChange)
                .semantics { contentDescription = title },
        ) {
            SettingsSwitch(checked, enabled = true)
        }
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String?,
    action: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val actionColor by animateGrayColor(MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.7f else 0.3f))
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }
        }
        TextButton(onClick = onClick, enabled = enabled) {
            Text(action, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = actionColor)
        }
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = RowMinHeight).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(ContinuousRoundedShape(12.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selected
            val selectionColor by animateGrayColor(MaterialTheme.colorScheme.onSurface.copy(alpha = if (isSelected) 0.1f else 0f))
            Box(
                modifier = Modifier.weight(1f).clip(ContinuousRoundedShape(9.dp))
                    .background(selectionColor)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(index) })
                    .heightIn(min = 40.dp).padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 14.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun mediaAccessLabel(context: Context): Pair<String, String> {
    val full = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_MEDIA_VIDEO,
    ) == PackageManager.PERMISSION_GRANTED
    if (full) return "已允许访问全部视频" to "全部可见"
    val partial = Build.VERSION.SDK_INT >= 34 && ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    ) == PackageManager.PERMISSION_GRANTED
    return if (partial) {
        "仅可访问你手动选择的视频" to "部分可见"
    } else {
        "尚未授予媒体访问权限" to "不可见"
    }
}

private fun appVersion(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "-"
}.getOrDefault("-")

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
