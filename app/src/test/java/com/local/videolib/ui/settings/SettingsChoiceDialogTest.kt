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

    @Test fun sortUsesTheBottomChoiceDialogAndPersistsTheChosenValue() {
        val (preference, expected) = compose.runOnIdle {
            val manager = compose.activity.supportFragmentManager
            val settings = manager.findFragmentById(R.id.settings_container) as OneUiSettingsFragment
            val sort = requireNotNull(settings.findPreference<ListPreference>("sort"))
            settings.onDisplayPreferenceDialog(sort)
            manager.executePendingTransactions()
            val fragment = manager.fragments.filterIsInstance<DialogFragment>().single()
            val dialog = fragment.requireDialog() as AlertDialog
            val list = requireNotNull(dialog.listView)
            assertEquals(sort.entries.map { it.toString() }, (0 until list.count).map { list.adapter.getItem(it).toString() })
            assertEquals(sort.findIndexOfValue(sort.value), list.checkedItemPosition)
            assertEquals(android.view.Gravity.BOTTOM, dialog.window!!.attributes.gravity and android.view.Gravity.VERTICAL_GRAVITY_MASK)
            assertEquals(compose.activity.getString(android.R.string.cancel),
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).text.toString())
            val target = (list.checkedItemPosition + 1) % list.count
            list.performItemClick(list.adapter.getView(target, null, list), target, list.adapter.getItemId(target))
            sort to sort.entryValues[target].toString()
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(expected, preference.value)
            assertEquals(expected, com.local.videolib.data.PrefsStore(compose.activity).sortName)
        }
    }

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
