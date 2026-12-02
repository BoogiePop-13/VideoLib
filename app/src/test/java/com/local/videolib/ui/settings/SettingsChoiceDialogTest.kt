package com.local.videolib.ui.settings

import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.fragment.app.DialogFragment
import androidx.preference.ListPreference
import com.local.videolib.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
class SettingsChoiceDialogTest {
    @get:Rule val compose = createAndroidComposeRule<SettingsActivity>()

    @Test fun viewModeUsesTheNativeListDialogAndStillSavesAnOption() {
        val (preference, expected) = compose.runOnIdle {
            val manager = compose.activity.supportFragmentManager
            val settings = manager.findFragmentById(R.id.settings_container) as OneUiSettingsFragment
            val preference = requireNotNull(settings.findPreference<ListPreference>("view_mode"))
            settings.onDisplayPreferenceDialog(preference)
            manager.executePendingTransactions()

            val dialogFragment = manager.fragments.filterIsInstance<DialogFragment>().single()
            assertTrue(dialogFragment is OneUiListPreferenceDialogFragment)
            val dialog = dialogFragment.requireDialog() as AlertDialog
            val attributes = requireNotNull(dialog.window).attributes
            assertTrue(attributes.dimAmount > 0f)
            assertTrue(attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0)

            val list = requireNotNull(dialog.listView)
            val oldIndex = preference.findIndexOfValue(preference.value)
            val newIndex = (oldIndex + 1) % preference.entryValues.size
            val row = list.adapter.getView(newIndex, null, list)
            list.performItemClick(row, newIndex, list.adapter.getItemId(newIndex))
            preference to preference.entryValues[newIndex].toString()
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(expected, preference.value) }
    }
}
