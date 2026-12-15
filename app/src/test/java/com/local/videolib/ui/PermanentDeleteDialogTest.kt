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

    @Test fun folderRemovalExplainsTheScopeAndStillRequiresAConfirmClick() {
        val activity = controller.get()
        var applied = 0
        var dismissed = 0
        val dialog = createRemoveFoldersDialog(activity, 6, { applied++ }, { dismissed++ })
        dialog.show()
        try {
            assertAlignedWithEditPill(dialog)
            val message = requireNotNull(dialog.findViewById<android.widget.TextView>(android.R.id.message))
            assertTrue(message.text.contains("6 个视频"))
            assertTrue(message.text.contains("照片"))
            assertEquals(0, applied)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, dismissed)
            assertEquals(0, applied)
        } finally { dialog.dismiss() }
    }

    @Test fun emptyFolderConfirmationOnlyRemovesItsRecord() {
        val dialog = createRemoveFoldersDialog(controller.get(), 0, {}, {})
        dialog.show()
        try {
            assertEquals("移除", dialog.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
            assertTrue(dialog.findViewById<android.widget.TextView>(android.R.id.message)!!.text.contains("仅移除"))
        } finally { dialog.dismiss() }
    }

    @Test fun processingUsesTheGlassWithAnIndeterminateOneUiIndicator() {
        val dialog = createMediaBusyDialog(controller.get())
        dialog.show()
        try {
            val window = requireNotNull(dialog.window)
            assertTrue(window.attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0)
            val bar = window.decorView.findViewWithText("正在加载")
            assertTrue(bar is androidx.appcompat.widget.SeslProgressBar && bar.isIndeterminate)
        } finally { dialog.dismiss() }
    }

    private fun android.view.View.findViewWithText(description: String): android.view.View? {
        if (contentDescription == description) return this
        if (this is android.view.ViewGroup) {
            for (index in 0 until childCount) getChildAt(index).findViewWithText(description)?.let { return it }
        }
        return null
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
            // The public settings theme supplies the other three sides. The edit pill owns the bottom.
            expectedInsets.bottom = activity.resources.getDimensionPixelSize(R.dimen.trash_edit_pill_bottom_spacing)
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
