package com.local.videolib.ui.settings

import android.animation.ValueAnimator
import android.app.UiModeManager
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.preference.SwitchPreferenceCompat
import com.local.videolib.R
import com.local.videolib.ui.theme.oneUiAccentColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port-notnight")
class SettingsAppearanceTest {
    @get:Rule val compose = createAndroidComposeRule<SettingsActivity>()

    @Before fun verifyNormalAnimatorScale() {
        assertEquals(1f, ValueAnimator.getDurationScale(), 0f)
    }

    @Test fun enablingDarkModeSetsTheApplicationMode() {
        assertSwitch(initiallyDark = false, expectedMode = UiModeManager.MODE_NIGHT_YES)
    }

    @Test
    @Config(qualifiers = "w412dp-h892dp-port-night")
    fun disablingDarkModeExplicitlySetsLightMode() {
        assertSwitch(initiallyDark = true, expectedMode = UiModeManager.MODE_NIGHT_NO)
    }

    @Test fun rapidTapsApplyOnlyAfterTheLastSwitchAnimation() {
        val manager = compose.runOnIdle {
            val manager = requireNotNull(compose.activity.getSystemService(UiModeManager::class.java))
            val originalMode = shadowOf(manager).applicationNightMode
            val darkMode = appearanceSwitch("dark_mode")

            darkMode.performClick()
            assertEquals(true, darkMode.isChecked)
            advanceMainLooper(120)
            darkMode.performClick()
            assertEquals(false, darkMode.isChecked)
            advanceMainLooper(120)
            darkMode.performClick()
            assertEquals(true, darkMode.isChecked)

            // The first tap's deadline passes while the last thumb animation is still running.
            advanceMainLooper(180)
            assertEquals(originalMode, shadowOf(manager).applicationNightMode)
            manager
        }

        advanceMainLooper(600)
        assertEquals(UiModeManager.MODE_NIGHT_YES, shadowOf(manager).applicationNightMode)
    }

    @Test fun disablingMonetRecreatesAfterTheAnimation() {
        val originalActivity = compose.runOnIdle {
            val activity = compose.activity
            val originalAccent = activity.oneUiAccentColor()
            val monet = appearanceSwitch("monet_colors")

            assertTrue(monet.isChecked)
            monet.performClick()
            assertFalse(monet.isChecked)
            advanceMainLooper(180)
            assertFalse(activity.isDestroyed)
            assertEquals(originalAccent, activity.oneUiAccentColor())
            activity
        }

        advanceMainLooper(600)
        compose.runOnIdle {
            val recreated = compose.activity
            assertTrue(originalActivity.isDestroyed)
            assertNotSame(originalActivity, recreated)
            assertFalse(appearanceSwitch("monet_colors").isChecked)
            assertEquals(recreated.getColor(R.color.videolib_fixed_blue_light), recreated.oneUiAccentColor())
        }
    }

    private fun assertSwitch(initiallyDark: Boolean, expectedMode: Int) {
        val (manager, originalSystemMode) = compose.runOnIdle {
            val manager = requireNotNull(compose.activity.getSystemService(UiModeManager::class.java))
            val originalSystemMode = manager.nightMode
            val originalAppMode = shadowOf(manager).applicationNightMode
            val darkMode = appearanceSwitch("dark_mode")

            assertEquals(initiallyDark, darkMode.isChecked)
            darkMode.performClick()
            assertEquals(!initiallyDark, darkMode.isChecked)
            assertEquals(originalAppMode, shadowOf(manager).applicationNightMode)
            assertEquals(originalSystemMode, manager.nightMode)
            manager to originalSystemMode
        }

        advanceMainLooper(600)
        assertEquals(expectedMode, shadowOf(manager).applicationNightMode)
        assertEquals(originalSystemMode, manager.nightMode)
    }

    private fun appearanceSwitch(key: String): SwitchPreferenceCompat {
        val activity = compose.activity
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as OneUiSettingsFragment
        return requireNotNull(fragment.findPreference<SwitchPreferenceCompat>(key))
    }

    private fun advanceMainLooper(milliseconds: Long) =
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(milliseconds))
}
