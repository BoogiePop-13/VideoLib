package com.local.videolib.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** A notification resumes its existing window. No media path is accepted from the launcher. */
internal object PlaybackReturn {
    private fun libraryAlias(context: Context) =
        ComponentName(context.packageName, context.packageName + ".player.ResumeLibraryPlayback")

    fun intent(context: Context, libraryWindow: Boolean): Intent =
        Intent(PlaybackService.ACTION_RESUME)
            .setComponent(if (libraryWindow) libraryAlias(context) else ComponentName(context, PlayerActivity::class.java))
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun isLibraryResume(context: Context, source: Intent): Boolean =
        source.component == libraryAlias(context) && source.action == PlaybackService.ACTION_RESUME
}
