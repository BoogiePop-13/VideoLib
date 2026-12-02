package com.local.videolib.ui.settings

class BackgroundPlaybackSettingsActivity : OneUiSettingsActivity("后台播放") {
    override fun createSettingsFragment() = OneUiBackgroundPlaybackFragment()
}
