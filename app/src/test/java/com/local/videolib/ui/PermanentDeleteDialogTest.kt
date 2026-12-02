package com.local.videolib.ui

import android.graphics.Rect
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.local.videolib.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PermanentDeleteDialogTest {
    private lateinit var controller: ActivityController<AppCompatActivity>

    @Before fun startLibraryActivity() {
        controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(R.style.Theme_VideoLib_Library)
        controller.setup().visible()
    }

    @After fun destroyLibraryActivity() {
        controller.pause().stop().destroy()
    }

    @Test fun nativeConfirmationDimsOnlyTheWindowBehindItAndUsesTheSettingsAccent() {
        val activity = controller.get()
        var confirmed = 0
        var canceled = 0
        val dialog = createTrashActionDialog(activity, SystemMediaAction.DELETE, 2, { confirmed++ }, { canceled++ })
        dialog.show()
        try {
            assertAlignedWithEditPill(dialog)
            val attributes = requireNotNull(dialog.window).attributes
            assertTrue(attributes.dimAmount > 0f)
            assertTrue(attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0)
            val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            assertEquals("永久删除", positive.text.toString())
            assertEquals(activity.getColor(R.color.settings_accent), positive.currentTextColor)
            positive.performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, confirmed)
            assertEquals(0, canceled)
        } finally {
            dialog.dismiss()
        }
    }

    @Test fun negativeActionAndSystemCancelNeverConfirmDeletion() {
        val activity = controller.get()
        var confirmed = 0
        var canceled = 0
        val negativeDialog = createTrashActionDialog(activity, SystemMediaAction.DELETE, 1, { confirmed++ }, { canceled++ })
        negativeDialog.show()
        try {
            negativeDialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, canceled)
        } finally {
            negativeDialog.dismiss()
        }

        val canceledDialog = createTrashActionDialog(activity, SystemMediaAction.DELETE, 1, { confirmed++ }, { canceled++ })
        canceledDialog.show()
        try {
            canceledDialog.cancel()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(2, canceled)
            assertEquals(0, confirmed)
        } finally {
            canceledDialog.dismiss()
        }
    }

    @Test fun restoreAlignsWithTheEditPillAndOnlyConfirmsFromItsPositiveAction() {
        val activity = controller.get()
        var confirmed = 0
        var canceled = 0
        val dialog = createTrashActionDialog(activity, SystemMediaAction.RESTORE, 1, { confirmed++ }, { canceled++ })
        dialog.show()
        try {
            assertAlignedWithEditPill(dialog)
            val window = requireNotNull(dialog.window)
            val expectedInsets = Rect()
            dialog.context.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground)).use {
                requireNotNull(it.getDrawable(0)).getPadding(expectedInsets)
            }
            val actualInsets = Rect()
            requireNotNull(window.decorView.background).getPadding(actualInsets)
            assertEquals(expectedInsets, actualInsets)
            assertTrue(window.attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0)

            val restore = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            assertEquals("恢复", restore.text.toString())
            assertEquals(0, confirmed)
            restore.performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, confirmed)
            assertEquals(0, canceled)
        } finally {
            dialog.dismiss()
        }
    }

    private fun assertAlignedWithEditPill(dialog: AlertDialog) {
        val window = requireNotNull(dialog.window)
        val insets = Rect()
        requireNotNull(window.decorView.background).getPadding(insets)
        assertEquals(Gravity.BOTTOM, window.attributes.gravity and Gravity.VERTICAL_GRAVITY_MASK)
        assertEquals(dialog.context.resources.getDimensionPixelSize(R.dimen.trash_edit_pill_bottom_spacing), insets.bottom)
    }
}
