package com.local.videolib.ui.settings

import android.Manifest
import android.app.UiModeManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.TwoStatePreference
import com.local.videolib.R
import com.local.videolib.data.SortOption
import com.local.videolib.ui.components.useOneUiDialogGlass
import dev.oneuiproject.oneui.ktx.onClick
import dev.oneuiproject.oneui.ktx.onNewValue
import dev.oneuiproject.oneui.ktx.provideSummary
import dev.oneuiproject.oneui.ktx.setSummaryUpdatable
import kotlinx.coroutines.launch

/** Native preferences follow sample-app, with writes routed to the existing SettingsViewModel. */
class OneUiSettingsFragment : OneUiGlassPreferenceFragment() {
    private val viewModel by activityViewModels<SettingsViewModel>()
    private var activeDialog: AlertDialog? = null

    private data class Status(
        val resumeCount: Int,
        val cacheCount: Int,
        val cacheBytes: Long,
        val cacheBusy: Boolean,
        val backgroundEnabled: Boolean,
    )

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.oneui_settings, rootKey)
        val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        bindToggle("dark_mode", nightMode == Configuration.UI_MODE_NIGHT_YES) { enabled ->
            val mode = if (enabled) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
            (requireActivity() as OneUiSettingsActivity).refreshAppearanceAfterSwitch(mode)
        }
        bindToggle("monet_colors", viewModel.monetColorsEnabled) { enabled ->
            viewModel.updateMonetColors(enabled)
            (requireActivity() as OneUiSettingsActivity).refreshAppearanceAfterSwitch()
        }
        bindChoice("view_mode", viewModel.viewMode.toString()) { viewModel.updateViewMode(it.toInt()) }
        bindChoice("sort", viewModel.sort.name) { viewModel.updateSort(SortOption.valueOf(it)) }
        bindChoice("scrubbing", if (viewModel.fineScrubbingEnabled) "fine" else "standard") {
            viewModel.updateFineScrubbing(it == "fine")
        }
        bindToggle("show_hidden", viewModel.showHidden, viewModel::updateShowHidden)
        bindToggle("samsung_video_player", viewModel.useSamsungVideoPlayer, viewModel::updateUseSamsungVideoPlayer)
        bindToggle("pip", viewModel.autoPipEnabled, viewModel::updateAutoPipEnabled)
        bindToggle("long_press_speed", viewModel.longPressSpeed, viewModel::updateLongPressSpeed)
        bindToggle("seek_preview", viewModel.seekPreviewEnabled, viewModel::updateSeekPreview)
        bindToggle("background_playback", viewModel.backgroundPlaybackEnabled, viewModel::updateBackgroundPlayback).apply {
            provideSummary(true) { if (it.isChecked) "已开启" else "已关闭" }
            onClick { startActivity(Intent(requireContext(), BackgroundPlaybackSettingsActivity::class.java)) }
        }
        preference<Preference>("resume").onClick {
            confirm("清除所有播放进度？", "清除已记录的视频播放位置。", "清除", viewModel::clearResumePositions)
        }
        preference<Preference>("cache").onClick {
            confirm("清理缩略图缓存？", "删除已生成的封面缓存，下次浏览时重新生成。", "清理") {
                viewModel.clearThumbnailCache()
            }
        }
        preference<Preference>("permission").onClick {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", requireContext().packageName, null)))
        }
        preference<Preference>("version").summary = requireContext().packageManager
            .getPackageInfo(requireContext().packageName, PackageManager.PackageInfoFlags.of(0)).versionName
        preference<Preference>("author")
        preference<Preference>("github")
        preference<Preference>("visibility")
        preference<Preference>("licenses").onClick {
            val license = requireContext().assets.open("licenses/oneui-design.LICENSE")
                .bufferedReader().use { it.readText() }
            activeDialog?.dismiss()
            activeDialog = AlertDialog.Builder(requireContext())
                .setTitle("图标与开源许可")
                .setMessage("One UI Design · MIT\nSESL、Compose、Media3、Haze · Apache-2.0\nLucide · ISC\n\n$license")
                .setPositiveButton("完成", null)
                .create()
                .apply {
                    useOneUiDialogGlass()
                    show()
                }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        disableSwitchClickRipples()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                snapshotFlow {
                    Status(viewModel.resumeCount, viewModel.cacheCount, viewModel.cacheBytes,
                        viewModel.cacheBusy, viewModel.backgroundPlaybackEnabled)
                }.collect { status ->
                    preference<Preference>("resume").apply {
                        isEnabled = status.resumeCount > 0
                        summary = if (status.resumeCount == 0) "暂无记录" else "已记录 ${status.resumeCount} 个视频的进度"
                    }
                    preference<Preference>("cache").apply {
                        isEnabled = status.cacheCount > 0 && !status.cacheBusy
                        summary = when {
                            status.cacheBusy -> "正在清理…"
                            status.cacheCount == 0 -> "暂无缓存"
                            else -> "${Formatter.formatFileSize(requireContext(), status.cacheBytes)} · ${status.cacheCount} 张"
                        }
                    }
                    preference<TwoStatePreference>("background_playback").isChecked = status.backgroundEnabled
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.reloadBackgroundPlaybackSettings()
        viewModel.refresh()
        val full = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_MEDIA_VIDEO) ==
            PackageManager.PERMISSION_GRANTED
        val partial = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
            PackageManager.PERMISSION_GRANTED
        preference<Preference>("permission").summary = when {
            full -> "已允许访问全部视频"
            partial -> "仅可访问手动选择的视频"
            else -> "尚未授予媒体访问权限"
        }
        preference<Preference>("visibility").summary = when {
            full -> "全部可见"
            partial -> "部分可见"
            else -> "暂无可访问的视频"
        }
    }

    override fun onDestroyView() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroyView()
    }

    private fun <T : Preference> preference(key: String): T = requireNotNull(findPreference<T>(key)).apply {
        isPersistent = false
        isIconSpaceReserved = false
    }

    private fun bindChoice(key: String, value: String, update: (String) -> Unit) {
        preference<ListPreference>(key).apply {
            this.value = value
            setSummaryUpdatable(true)
            onNewValue { update(it) }
        }
    }

    private fun bindToggle(key: String, checked: Boolean, update: (Boolean) -> Unit): TwoStatePreference =
        preference<TwoStatePreference>(key).apply {
            isChecked = checked
            onNewValue { update(it) }
        }

    private fun confirm(title: String, message: String, action: String, onConfirm: () -> Unit) {
        activeDialog?.dismiss()
        activeDialog = AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("取消", null)
            .setPositiveButton(action) { _, _ -> onConfirm() }
            .create()
            .apply {
                useOneUiDialogGlass()
                show()
            }
    }
}
