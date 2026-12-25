package com.local.videolib.ui.settings

import com.local.videolib.ui.applyLibraryPageTransitions

class SettingsActivity : OneUiSettingsActivity("设置") {
    override fun createSettingsFragment() = OneUiSettingsFragment()

    override fun applyPageTransitions() = applyLibraryPageTransitions()
}
