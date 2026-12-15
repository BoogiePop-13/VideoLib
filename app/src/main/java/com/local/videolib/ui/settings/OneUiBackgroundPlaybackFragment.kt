package com.local.videolib.ui.settings

import android.os.Bundle
import android.view.View
import androidx.fragment.app.activityViewModels
import androidx.preference.TwoStatePreference
import com.local.videolib.R
import dev.oneuiproject.oneui.ktx.onNewValue

class OneUiBackgroundPlaybackFragment : OneUiGlassPreferenceFragment() {
    private val viewModel by activityViewModels<SettingsViewModel> {
        androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(requireActivity().application)
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.oneui_background_playback, rootKey)
        bindToggle("enabled", viewModel.backgroundPlaybackEnabled, viewModel::updateBackgroundPlayback)
        bindToggle("return", viewModel.backgroundOnReturnEnabled, viewModel::updateBackgroundOnReturn)
        bindToggle("home", viewModel.backgroundOnHomeEnabled, viewModel::updateBackgroundOnHome)
        bindToggle("screen_off", viewModel.backgroundOnScreenOffEnabled, viewModel::updateBackgroundOnScreenOff)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        disableSwitchClickRipples()
    }

    private fun bindToggle(key: String, checked: Boolean, update: (Boolean) -> Unit) {
        requireNotNull(findPreference<TwoStatePreference>(key)).apply {
            isPersistent = false
            isIconSpaceReserved = false
            isChecked = checked
            onNewValue { update(it) }
        }
    }
}
