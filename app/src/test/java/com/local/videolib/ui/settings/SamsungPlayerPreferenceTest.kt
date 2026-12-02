package com.local.videolib.ui.settings

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.preference.ListPreference
import androidx.preference.SwitchPreferenceCompat
import androidx.preference.TwoStatePreference
import com.local.videolib.R
import com.local.videolib.data.PrefsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
class SamsungPlayerPreferenceTest {
    @get:Rule val compose = createAndroidComposeRule<SettingsActivity>()

    @Test fun playbackSwitchDefaultsOffAndPersistsBothChoices() {
        compose.runOnIdle {
            val activity = compose.activity
            val settings = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as OneUiSettingsFragment
            val preference = requireNotNull(settings.findPreference<SwitchPreferenceCompat>("samsung_video_player"))
            assertFalse(preference.isChecked)
            assertFalse(PrefsStore(activity).useSamsungVideoPlayer)
            preference.performClick()
            assertTrue(PrefsStore(activity).useSamsungVideoPlayer)
            preference.performClick()
            assertFalse(PrefsStore(activity).useSamsungVideoPlayer)
        }
    }

    @Test fun samsungPlayerModeDisablesBuiltInPlaybackOptionsUntilSwitchedBack() {
        compose.runOnIdle {
            val settings = compose.activity.supportFragmentManager
                .findFragmentById(R.id.settings_container) as OneUiSettingsFragment
            val samsung = requireNotNull(settings.findPreference<SwitchPreferenceCompat>("samsung_video_player"))
            val switches = listOf("background_playback", "pip", "long_press_speed", "seek_preview").map { key ->
                requireNotNull(settings.findPreference<TwoStatePreference>(key))
            }
            val scrubbing = requireNotNull(settings.findPreference<ListPreference>("scrubbing"))
            val options = switches + scrubbing
            val checkedBefore = switches.map { it.isChecked }
            val scrubbingBefore = scrubbing.value

            assertFalse(samsung.isChecked)
            options.forEach { assertTrue(it.key, it.isEnabled) }

            samsung.performClick()
            assertTrue(samsung.isChecked)
            assertTrue(samsung.isEnabled)
            options.forEach { assertFalse(it.key, it.isEnabled) }
            options.forEach { it.performClick() }
            assertEquals(checkedBefore, switches.map { it.isChecked })
            assertEquals(scrubbingBefore, scrubbing.value)

            samsung.performClick()
            assertFalse(samsung.isChecked)
            options.forEach { assertTrue(it.key, it.isEnabled) }
            assertEquals(checkedBefore, switches.map { it.isChecked })
            assertEquals(scrubbingBefore, scrubbing.value)
        }
    }
}
