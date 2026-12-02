package com.local.videolib.ui.settings

import android.content.Context
import android.widget.Checkable
import android.widget.TextView
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.local.videolib.R
import com.local.videolib.data.PrefsStore
import com.local.videolib.ui.theme.oneUiAccentColor
import com.local.videolib.ui.theme.oneUiSettingsTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsDynamicColorsTest {
    private lateinit var activity: ActivityController<AppCompatActivity>
    private val context get() = activity.get()

    @Before fun createSettingsTheme() {
        activity = createThemedActivity()
    }

    @After fun destroySettingsTheme() {
        if (::activity.isInitialized) activity.pause().stop().destroy()
    }

    @Test fun lightActivityUsesTheSystemMonetPrimaryPalette() {
        val primary = context.getColor(android.R.color.system_accent1_600)
        assertEquals(R.style.Theme_VideoLib_Settings, context.oneUiSettingsTheme())
        assertEquals(primary, context.oneUiAccentColor())
        assertEquals(primary, context.getColor(R.color.settings_accent))
        assertEquals(context.getColor(android.R.color.system_accent1_0), context.getColor(R.color.settings_on_accent))
        assertAccentColors(context, primary)
    }

    @Test @Config(qualifiers = "night")
    fun darkActivityUsesTheSystemMonetPrimaryPalette() {
        val primary = context.getColor(android.R.color.system_accent1_200)
        assertEquals(primary, context.getColor(R.color.settings_accent))
        assertEquals(context.getColor(android.R.color.system_accent1_800), context.getColor(R.color.settings_on_accent))
        assertAccentColors(context, primary)
    }

    @Test fun lightNativeSwitchUsesTheDynamicPrimary() = assertSwitchColor()

    @Test @Config(qualifiers = "night")
    fun darkNativeSwitchUsesTheDynamicPrimary() = assertSwitchColor()

    @Test fun lightChoiceDialogKeepsTheActivityDynamicColors() = assertDialogColors()

    @Test @Config(qualifiers = "night")
    fun darkChoiceDialogKeepsTheActivityDynamicColors() = assertDialogColors()

    @Test fun lightDialogActionTextUsesTheDynamicAccent() = assertDialogActionColors()

    @Test @Config(qualifiers = "night")
    fun darkDialogActionTextUsesTheDynamicAccent() = assertDialogActionColors()

    @Test fun lightSelectedChoiceTextUsesTheDynamicAccent() = assertSelectedChoiceColors()

    @Test @Config(qualifiers = "night")
    fun darkSelectedChoiceTextUsesTheDynamicAccent() = assertSelectedChoiceColors()

    @Test fun lightActivityUsesTheFixedPaletteWhenMonetIsOff() {
        assertFixedPalette(R.color.videolib_fixed_blue_light, android.R.color.white)
    }

    @Test @Config(qualifiers = "night")
    fun darkActivityUsesTheFixedPaletteWhenMonetIsOff() {
        assertFixedPalette(R.color.videolib_fixed_blue_dark, R.color.videolib_on_fixed_blue_dark)
    }

    private fun createThemedActivity(): ActivityController<AppCompatActivity> {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().apply { setTheme(oneUiSettingsTheme()) }
        return controller.setup().visible()
    }

    private fun assertFixedPalette(accentRes: Int, onAccentRes: Int) {
        val prefs = PrefsStore(context)
        prefs.monetColorsEnabled = false
        try {
            assertEquals(false, PrefsStore(context).monetColorsEnabled)
            assertEquals(R.style.Theme_VideoLib_Settings_Fixed, context.oneUiSettingsTheme())
            val fixedActivity = createThemedActivity()
            try {
                val fixed = fixedActivity.get()
                val primary = fixed.getColor(accentRes)
                assertEquals(primary, fixed.oneUiAccentColor())
                assertEquals(fixed.getColor(onAccentRes), themeColor(fixed, R.attr.videoLibOnAccent))
                assertAccentColors(fixed, primary)
                assertSwitchColor(fixed, primary)
                assertSelectedChoiceColors(fixed, primary)
                assertDialogActionColors(fixed, primary)
            } finally {
                fixedActivity.pause().stop().destroy()
            }
        } finally {
            prefs.monetColorsEnabled = true
        }
        assertEquals(R.style.Theme_VideoLib_Settings, context.oneUiSettingsTheme())
    }

    private fun assertDialogActionColors(
        context: Context = this.context,
        expected: Int = context.getColor(R.color.settings_accent),
    ) {
        val dialog = AlertDialog.Builder(context)
            .setMessage("继续当前操作？")
            .setPositiveButton("完成", null)
            .setNegativeButton("取消", null)
            .setNeutralButton("重置", null)
            .show()
        try {
            for (id in intArrayOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)) {
                assertEquals(expected, dialog.getButton(id).currentTextColor)
            }
            val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positive.isEnabled = false
            positive.jumpDrawablesToCurrentState()
            positive.stateListAnimator?.jumpToCurrentState()
            assertEquals(expected, positive.currentTextColor)
            assertEquals(0.4f, positive.alpha, 0.01f)
        } finally {
            dialog.dismiss()
        }
    }

    private fun assertSelectedChoiceColors(
        context: Context = this.context,
        expected: Int = context.getColor(R.color.settings_accent),
    ) {
        val dialog = AlertDialog.Builder(context)
            .setSingleChoiceItems(arrayOf("标准", "精细"), 0, null)
            .show()
        try {
            val list = dialog.listView
            val row = list.adapter.getView(0, null, list) as TextView
            val checked = row as Checkable
            checked.isChecked = true
            assertEquals(expected, row.currentTextColor)
            checked.isChecked = false
            assertNotEquals(expected, row.currentTextColor)
        } finally {
            dialog.dismiss()
        }
    }

    private fun assertSwitchColor(
        context: Context = this.context,
        expected: Int = context.getColor(R.color.settings_accent),
    ) {
        val track = SwitchCompat(context).trackDrawable.apply {
            state = intArrayOf(android.R.attr.state_enabled, android.R.attr.state_checked)
        }.current as LayerDrawable
        val shape = track.findDrawableByLayerId(androidx.appcompat.R.id.sesl_switch_track_on) as GradientDrawable
        assertEquals(expected, requireNotNull(shape.color).defaultColor)
    }

    private fun assertDialogColors() {
        val dialog = AlertDialog.Builder(context)
            .setSingleChoiceItems(arrayOf("标准", "精细"), 0, null)
            .setPositiveButton("完成", null)
            .create()
        try {
            val expected = context.getColor(R.color.settings_accent)
            assertAccentColors(dialog.context, expected)
            dialog.show()
            assertAccentColors(dialog.getButton(AlertDialog.BUTTON_POSITIVE).context, expected)
        } finally {
            dialog.dismiss()
        }
    }

    private fun assertAccentColors(themedContext: Context, expected: Int) {
        val attributes = intArrayOf(
            androidx.appcompat.R.attr.colorPrimary, androidx.appcompat.R.attr.colorPrimaryDark,
            androidx.appcompat.R.attr.colorAccent, androidx.appcompat.R.attr.colorControlActivated,
            android.R.attr.colorPrimary, android.R.attr.colorPrimaryDark,
            android.R.attr.colorAccent, android.R.attr.colorControlActivated,
        )
        for (attribute in attributes) {
            assertEquals("Attribute $attribute must use the selected accent", expected,
                themeColor(themedContext, attribute))
        }
    }

    private fun themeColor(context: Context, attribute: Int): Int {
        val value = TypedValue()
        check(context.theme.resolveAttribute(attribute, value, true))
        return value.data
    }
}
