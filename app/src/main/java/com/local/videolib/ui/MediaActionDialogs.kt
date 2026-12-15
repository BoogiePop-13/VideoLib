package com.local.videolib.ui

import android.content.Context
import android.view.Gravity
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import com.local.videolib.R
import com.local.videolib.ui.components.createOneUiLoadingIndicator
import com.local.videolib.ui.components.useOneUiDialogGlass
import com.local.videolib.ui.theme.oneUiSettingsTheme
import kotlin.math.roundToInt

private fun dialogBuilder(context: Context): AlertDialog.Builder =
    AlertDialog.Builder(ContextThemeWrapper(context, context.oneUiSettingsTheme()),
        R.style.ThemeOverlay_VideoLib_Settings_AlertDialog)

private fun actionDialog(
    context: Context, title: String, message: String, label: String, onConfirm: () -> Unit, onCancel: () -> Unit,
): AlertDialog = dialogBuilder(context)
    .setTitle(title)
    .setMessage(message)
    .setNegativeButton("取消") { _, _ -> onCancel() }
    .setPositiveButton(label) { _, _ -> onConfirm() }
    .setOnCancelListener { onCancel() }
    .create()
    .apply {
        setCanceledOnTouchOutside(true)
        useOneUiDialogGlass(context.resources.getDimensionPixelSize(R.dimen.trash_edit_pill_bottom_spacing))
    }

internal fun createRemoveFoldersDialog(
    context: Context, videoCount: Int, onConfirm: () -> Unit, onCancel: () -> Unit,
): AlertDialog = if (videoCount == 0) {
    actionDialog(context, "移除空文件夹？", "仅移除本应用中的文件夹记录，手机上的文件将保留。",
        "移除", onConfirm, onCancel)
} else {
    actionDialog(context, "移入回收站？",
        "将所选文件夹中的 $videoCount 个视频移入系统回收站，照片和其他文件保留。空文件夹仅移除本应用内的记录。",
        "继续", onConfirm, onCancel)
}

internal fun createTrashActionDialog(
    context: Context, action: SystemMediaAction, videoCount: Int, onConfirm: () -> Unit, onCancel: () -> Unit,
): AlertDialog {
    val (label, message) = when (action) {
        SystemMediaAction.RESTORE -> "恢复" to "视频将移出回收站。"
        SystemMediaAction.DELETE -> "永久删除" to "此操作无法恢复。"
        else -> error("Invalid trash confirmation action: $action")
    }
    return actionDialog(context, "$label $videoCount 个视频？", message, label, onConfirm, onCancel)
}

internal fun createMediaBusyDialog(context: Context): AlertDialog {
    val indicator = createOneUiLoadingIndicator(context)
    val dp = context.resources.displayMetrics.density
    val size = (40 * dp).roundToInt()
    val padding = (18 * dp).roundToInt()
    val host = FrameLayout(indicator.context).apply {
        setPadding(0, padding, 0, padding)
        addView(indicator, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
    }
    return dialogBuilder(context).setTitle("正在处理").setView(host)
        .setCancelable(false).create().apply { useOneUiDialogGlass() }
}
