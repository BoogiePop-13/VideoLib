package com.local.videolib.ui

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

internal object SamsungVideoEditor {
    private const val PACKAGE = "com.sec.android.app.vepreload"
    private val activities = listOf(
        "$PACKAGE.activity.SimpleVideoEditActivity",
        "$PACKAGE.singleedit.activity.SimpleVideoEditActivity",
    )

    fun intentFor(context: Context, uri: Uri): Intent? {
        if (uri.scheme != "content" || uri.authority != "media") return null
        val component = activities.firstNotNullOfOrNull { name ->
            val candidate = ComponentName(PACKAGE, name)
            val info = try {
                context.packageManager.getActivityInfo(candidate, PackageManager.ComponentInfoFlags.of(0))
            } catch (_: PackageManager.NameNotFoundException) {
                return@firstNotNullOfOrNull null
            }
            candidate.takeIf {
                info.exported && info.enabled && info.applicationInfo?.enabled == true &&
                    (info.permission == null || context.checkSelfPermission(info.permission) == PackageManager.PERMISSION_GRANTED)
            }
        } ?: return null

        // Studio 7.4's exported single-edit entry, verified against the native Gallery launch.
        // Give access only to the selected MediaStore URI; Studio owns its save/copy prompts.
        return Intent(Intent.ACTION_MAIN).apply {
            this.component = component
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(uri))
            putExtra("launch_from", "From Video Player")
            putExtra("video_type", "normal")
            putExtra("with_transition", false)
            clipData = ClipData.newRawUri("video", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
