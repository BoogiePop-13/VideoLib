package com.local.videolib.ui.components

import androidx.appcompat.app.AppCompatActivity
import com.local.videolib.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OneUiLoadingIndicatorTest {
    private lateinit var activity: ActivityController<AppCompatActivity>

    @Before fun createActivity() {
        activity = Robolectric.buildActivity(AppCompatActivity::class.java)
        activity.get().setTheme(R.style.Theme_VideoLib_Settings)
        activity.setup().visible()
    }

    @After fun destroyActivity() {
        if (::activity.isInitialized) activity.pause().stop().destroy()
    }

    @Test fun usesTheNativeIndeterminateDrawable() {
        val indicator = createOneUiLoadingIndicator(activity.get())
        assertTrue(indicator.isIndeterminate)
        assertNotNull(indicator.indeterminateDrawable)
        assertFalse(indicator.isClickable)
        assertEquals("正在加载", indicator.contentDescription)
    }

    @Test fun lightIndicatorUsesTheSystemMonetAccent() = assertAccent()

    @Test @Config(qualifiers = "night")
    fun darkIndicatorUsesTheSystemMonetAccent() = assertAccent()

    private fun assertAccent() {
        val indicator = createOneUiLoadingIndicator(activity.get())
        assertEquals(indicator.context.getColor(R.color.settings_accent),
            indicator.indeterminateTintList?.defaultColor)
    }
}
