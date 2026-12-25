package com.local.videolib.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class PrefsStore(context: Context) {

    private val prefs = context.getSharedPreferences("video_prefs", Context.MODE_PRIVATE)

    var monetColorsEnabled: Boolean
        get() = prefs.getBoolean(KEY_MONET_COLORS, true)
        set(value) = prefs.edit { putBoolean(KEY_MONET_COLORS, value) }

    internal fun observeMonetColors(onChanged: (Boolean) -> Unit): AutoCloseable {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_MONET_COLORS || key == null) onChanged(monetColorsEnabled)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onChanged(monetColorsEnabled)
        return AutoCloseable { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    var lastSpeed: Float
        get() = prefs.getFloat(KEY_SPEED, 1f)
        set(value) = prefs.edit().putFloat(KEY_SPEED, value).apply()

    var useSamsungVideoPlayer: Boolean
        get() = prefs.getBoolean(KEY_USE_SAMSUNG_VIDEO_PLAYER, false)
        set(value) = prefs.edit { putBoolean(KEY_USE_SAMSUNG_VIDEO_PLAYER, value) }

    var longPressSpeedEnabled: Boolean
        get() = prefs.getBoolean(KEY_LONG_PRESS_SPEED, true)
        set(value) = prefs.edit().putBoolean(KEY_LONG_PRESS_SPEED, value).apply()

    var seekPreviewEnabled: Boolean
        get() = prefs.getBoolean(KEY_SEEK_PREVIEW, true)
        set(value) = prefs.edit().putBoolean(KEY_SEEK_PREVIEW, value).apply()

    var fineScrubbingEnabled: Boolean
        get() = prefs.getBoolean(KEY_FINE_SCRUBBING, false)
        set(value) = prefs.edit().putBoolean(KEY_FINE_SCRUBBING, value).apply()

    fun resumePosition(videoId: String): Long = prefs.getLong("pos_$videoId", 0L)

    fun saveResumePosition(videoId: String, positionMs: Long) {
        if (!videoId.startsWith(LIBRARY_URI_PREFIX)) return
        prefs.edit().putLong("pos_$videoId", positionMs.coerceAtLeast(0L)).apply()
    }

    fun clearResumePosition(videoId: String) {
        prefs.edit().remove("pos_$videoId").apply()
    }

    internal fun observeResumeChanges(onChange: (String?) -> Unit): AutoCloseable {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when {
                key == null -> onChange(null)
                key.startsWith("pos_$LIBRARY_URI_PREFIX") -> onChange(key.removePrefix("pos_"))
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return AutoCloseable { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    /** 所有已记录播放进度的视频，用于网格上的"继续播放"进度条 */
    fun allResumePositions(): Map<String, Long> =
        prefs.all.entries
            .mapNotNull { (key, value) ->
                if (!key.startsWith("pos_")) return@mapNotNull null
                val id = key.removePrefix("pos_")
                if (!id.startsWith(LIBRARY_URI_PREFIX)) return@mapNotNull null
                val pos = (value as? Long) ?: return@mapNotNull null
                if (pos <= 3_000L) null else id to pos
            }
            .toMap()

    /** 清除所有播放进度记录（设置里"重置播放进度"用） */
    fun clearAllResumePositions() {
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("pos_") }.forEach { editor.remove(it) }
        editor.apply()
    }

    /** 小窗（画中画）播放：返回桌面时自动进入 */
    var autoPipEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PIP, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_PIP, value).apply()

    /** 离开播放页或锁屏后继续播放音频，默认关闭。 */
    var backgroundPlaybackEnabled: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND_PLAYBACK, false)
        set(value) = prefs.edit { putBoolean(KEY_BACKGROUND_PLAYBACK, value) }

    var backgroundOnReturnEnabled: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND_RETURN, true)
        set(value) = prefs.edit { putBoolean(KEY_BACKGROUND_RETURN, value) }

    var backgroundOnHomeEnabled: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND_HOME, true)
        set(value) = prefs.edit { putBoolean(KEY_BACKGROUND_HOME, value) }

    var backgroundOnScreenOffEnabled: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND_SCREEN_OFF, true)
        set(value) = prefs.edit { putBoolean(KEY_BACKGROUND_SCREEN_OFF, value) }

    val backgroundPlaybackOptions: BackgroundPlaybackOptions
        get() = BackgroundPlaybackOptions(
            enabled = backgroundPlaybackEnabled,
            continueOnReturn = backgroundOnReturnEnabled,
            continueOnHome = backgroundOnHomeEnabled,
            continueOnScreenOff = backgroundOnScreenOffEnabled,
        )

    /** Only persist the library tab, not a folder ID, search or selection. */
    internal var lastLibraryTab: Int
        get() = prefs.getInt(KEY_LAST_LIBRARY_TAB, 0).takeIf { it in 0..1 } ?: 0
        set(value) {
            if (value in 0..1 && lastLibraryTab != value) {
                prefs.edit { putInt(KEY_LAST_LIBRARY_TAB, value) }
            }
        }

    /** 视图模式：0 三列 / 1 两列 / 2 列表 */
    var viewMode: Int
        get() = prefs.getInt(KEY_VIEW_MODE, 0)
        set(value) = prefs.edit().putInt(KEY_VIEW_MODE, value).apply()

    /** 排序方式 */
    var sortName: String
        get() = prefs.getString(KEY_SORT, SortOption.DATE_DESC.name) ?: SortOption.DATE_DESC.name
        set(value) = prefs.edit().putString(KEY_SORT, value).apply()

    internal var groupFolderVideosByDate: Boolean
        get() = prefs.getBoolean("group_folder_videos_by_date", false)
        set(value) = prefs.edit { putBoolean("group_folder_videos_by_date", value) }

    /** 是否显示隐藏文件夹 */
    var showHiddenFolders: Boolean
        get() = prefs.getBoolean(KEY_SHOW_HIDDEN, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_HIDDEN, value).apply()

    private companion object {
        const val KEY_SPEED = "last_speed"
        const val KEY_MONET_COLORS = "monet_colors_enabled"
        const val KEY_USE_SAMSUNG_VIDEO_PLAYER = "use_samsung_video_player"
        const val KEY_LONG_PRESS_SPEED = "long_press_speed"
        const val KEY_SEEK_PREVIEW = "seek_preview_enabled"
        const val KEY_FINE_SCRUBBING = "fine_scrubbing_enabled"
        const val KEY_LAST_LIBRARY_TAB = "last_library_tab"
        const val KEY_VIEW_MODE = "view_mode"
        const val KEY_AUTO_PIP = "pip_enabled"
        const val KEY_BACKGROUND_PLAYBACK = "background_playback"
        const val KEY_BACKGROUND_RETURN = "background_continue_on_return"
        const val KEY_BACKGROUND_HOME = "background_continue_on_home"
        const val KEY_BACKGROUND_SCREEN_OFF = "background_continue_on_screen_off"
        const val KEY_SORT = "sort_mode"
        const val KEY_SHOW_HIDDEN = "show_hidden"
    }
}
