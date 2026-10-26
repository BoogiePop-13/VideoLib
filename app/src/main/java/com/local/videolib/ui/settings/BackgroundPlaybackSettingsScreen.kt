package com.local.videolib.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackgroundPlaybackSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item { SettingsHeader(onBack = onBack, title = "后台播放") }
        item {
            Section {
                SwitchRow(
                    title = "启用后台播放",
                    subtitle = "按下面选择的情况继续播放声音",
                    checked = viewModel.backgroundPlaybackEnabled,
                    onCheckedChange = viewModel::updateBackgroundPlayback,
                )
            }
        }
        item {
            Section {
                SwitchRow(
                    title = "视频播放页返回后继续播放",
                    subtitle = "侧边返回或点击播放页返回按钮",
                    checked = viewModel.backgroundOnReturnEnabled,
                    onCheckedChange = viewModel::updateBackgroundOnReturn,
                    enabled = viewModel.backgroundPlaybackEnabled,
                )
                RowDivider()
                SwitchRow(
                    title = "返回桌面后继续播放",
                    subtitle = "从底部上滑返回桌面",
                    checked = viewModel.backgroundOnHomeEnabled,
                    onCheckedChange = viewModel::updateBackgroundOnHome,
                    enabled = viewModel.backgroundPlaybackEnabled,
                )
                RowDivider()
                SwitchRow(
                    title = "关闭手机屏幕继续播放",
                    subtitle = "熄屏后继续播放音频",
                    checked = viewModel.backgroundOnScreenOffEnabled,
                    onCheckedChange = viewModel::updateBackgroundOnScreenOff,
                    enabled = viewModel.backgroundPlaybackEnabled,
                )
            }
        }
        item {
            Text(
                text = "未允许返回桌面后后台播放时，小窗播放仍按原设置生效。",
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 18.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
