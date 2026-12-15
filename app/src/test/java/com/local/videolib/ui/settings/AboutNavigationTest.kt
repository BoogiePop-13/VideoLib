package com.local.videolib.ui.settings

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario
import com.local.videolib.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-port")
class AboutNavigationTest {
    @Test fun aboutPreferenceOpensTheAboutPage() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val settings = activity.supportFragmentManager
                    .findFragmentById(R.id.settings_container) as OneUiSettingsFragment
                val about = requireNotNull(settings.findPreference<Preference>("about"))

                about.performClick()

                val intent = requireNotNull(shadowOf(activity).nextStartedActivity)
                assertEquals(ComponentName(activity, AboutActivity::class.java), intent.component)
            }
        }
    }

    @Test fun githubButtonOpensTheAuthorsProfile() {
        ActivityScenario.launch(AboutActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val github = requireNotNull(activity.findViewById<View>(R.id.about_github))

                assertTrue(github.performClick())

                val intent = requireNotNull(shadowOf(activity).nextStartedActivity)
                assertEquals(Intent.ACTION_VIEW, intent.action)
                assertEquals(Uri.parse("https://github.com/BoogiePop-13"), intent.data)
            }
        }
    }
}
