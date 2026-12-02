package com.local.videolib.player

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast

internal object SamsungVideoPlayer {
    private const val PACKAGE_NAME = "com.samsung.android.video"

    internal fun viewIntent(uri: Uri, mime: String): Intent =
        Intent(Intent.ACTION_VIEW)
            .setPackage(PACKAGE_NAME)
            .setDataAndType(uri, mime)
            .apply { clipData = ClipData.newRawUri("video", uri) }
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    internal fun hasSystemHandler(context: Context, intent: Intent): Boolean {
        val flags = PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY
        return context.packageManager
            .queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
            .any { result ->
                val activity = result.activityInfo ?: return@any false
                activity.packageName == PACKAGE_NAME &&
                    activity.exported && activity.enabled && activity.applicationInfo?.enabled == true
            }
    }

    fun open(context: Context, uri: Uri, mime: String): Boolean {
        val intent = viewIntent(uri, mime)
        val opened = try {
            if (!hasSystemHandler(context, intent)) {
                false
            } else {
                if (!context.hasActivity()) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
        if (!opened) Toast.makeText(context, "无法使用三星视频播放器打开此视频", Toast.LENGTH_SHORT).show()
        return opened
    }

    private tailrec fun Context.hasActivity(): Boolean = when (this) {
        is Activity -> true
        is ContextWrapper -> baseContext.hasActivity()
        else -> false
    }
}
