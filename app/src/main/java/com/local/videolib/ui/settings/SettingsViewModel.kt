package com.local.videolib.ui.settings

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.SortOption
import com.local.videolib.data.VideoRepository
import kotlinx.coroutines.launch

/**
 * 设置页状态：所有项都直接落到 SharedPreferences，主页读取同一份。
 */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PrefsStore(application)
    private val repository = VideoRepository.getInstance(application)

    val monetColorsEnabled: Boolean get() = prefs.monetColorsEnabled
    val useSamsungVideoPlayer: Boolean get() = prefs.useSamsungVideoPlayer

    fun updateMonetColors(enabled: Boolean) {
        prefs.monetColorsEnabled = enabled
    }

    fun updateUseSamsungVideoPlayer(enabled: Boolean) {
        prefs.useSamsungVideoPlayer = enabled
    }

    var viewMode by mutableStateOf(prefs.viewMode)
        private set

    var sort by mutableStateOf(
        runCatching { SortOption.valueOf(prefs.sortName) }.getOrDefault(SortOption.DATE_DESC),
    )
        private set

    var showHidden by mutableStateOf(prefs.showHiddenFolders)
        private set

    var longPressSpeed by mutableStateOf(prefs.longPressSpeedEnabled)
        private set

    var seekPreviewEnabled by mutableStateOf(prefs.seekPreviewEnabled)
        private set

    var fineScrubbingEnabled by mutableStateOf(prefs.fineScrubbingEnabled)
        private set

    var autoPipEnabled by mutableStateOf(prefs.autoPipEnabled)
        private set

    var backgroundPlaybackEnabled by mutableStateOf(prefs.backgroundPlaybackEnabled)
        private set

    var backgroundOnReturnEnabled by mutableStateOf(prefs.backgroundOnReturnEnabled)
        private set

    var backgroundOnHomeEnabled by mutableStateOf(prefs.backgroundOnHomeEnabled)
        private set

    var backgroundOnScreenOffEnabled by mutableStateOf(prefs.backgroundOnScreenOffEnabled)
        private set

    /** 已有播放进度的视频数 */
    var resumeCount by mutableStateOf(0)
        private set

    var cacheCount by mutableStateOf(0)
        private set

    var cacheBytes by mutableStateOf(0L)
        private set

    var cacheBusy by mutableStateOf(false)
        private set

    init {
        refresh()
    }

    fun refresh() {
        resumeCount = prefs.allResumePositions().size
        viewModelScope.launch {
            val (count, bytes) = repository.thumbCacheStats()
            cacheCount = count
            cacheBytes = bytes
        }
    }

    fun updateViewMode(mode: Int) {
        viewMode = mode
        prefs.viewMode = mode
    }

    fun updateSort(option: SortOption) {
        sort = option
        prefs.sortName = option.name
    }

    fun updateShowHidden(value: Boolean) {
        showHidden = value
        prefs.showHiddenFolders = value
    }

    fun updateLongPressSpeed(value: Boolean) {
        longPressSpeed = value
        prefs.longPressSpeedEnabled = value
    }

    fun updateSeekPreview(value: Boolean) {
        seekPreviewEnabled = value
        prefs.seekPreviewEnabled = value
    }

    fun updateFineScrubbing(value: Boolean) {
        fineScrubbingEnabled = value
        prefs.fineScrubbingEnabled = value
    }

    fun updateAutoPipEnabled(value: Boolean) {
        autoPipEnabled = value
        prefs.autoPipEnabled = value
    }

    fun updateBackgroundPlayback(value: Boolean) {
        backgroundPlaybackEnabled = value
        prefs.backgroundPlaybackEnabled = value
    }

    fun reloadBackgroundPlaybackSettings() {
        val options = prefs.backgroundPlaybackOptions
        backgroundPlaybackEnabled = options.enabled
        backgroundOnReturnEnabled = options.continueOnReturn
        backgroundOnHomeEnabled = options.continueOnHome
        backgroundOnScreenOffEnabled = options.continueOnScreenOff
    }

    fun updateBackgroundOnReturn(value: Boolean) {
        backgroundOnReturnEnabled = value
        prefs.backgroundOnReturnEnabled = value
    }

    fun updateBackgroundOnHome(value: Boolean) {
        backgroundOnHomeEnabled = value
        prefs.backgroundOnHomeEnabled = value
    }

    fun updateBackgroundOnScreenOff(value: Boolean) {
        backgroundOnScreenOffEnabled = value
        prefs.backgroundOnScreenOffEnabled = value
    }

    fun clearResumePositions() {
        prefs.clearAllResumePositions()
        resumeCount = 0
    }

    fun clearThumbnailCache(onDone: () -> Unit = {}) {
        if (cacheBusy) return
        cacheBusy = true
        viewModelScope.launch {
            repository.clearThumbnailCache()
            val (count, bytes) = repository.thumbCacheStats()
            cacheCount = count
            cacheBytes = bytes
            cacheBusy = false
            onDone()
        }
    }
}
