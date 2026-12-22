package com.local.videolib.player

import android.app.Activity
import android.app.PictureInPictureParams
import java.lang.ref.WeakReference

/** Only the library task may move back. Moving the pinned player would dismiss PiP. */
internal class PlayerPipEntry(private val player: Activity) {
    private var sourceTaskId: Int? = null

    fun enter(params: PictureInPictureParams, manual: Boolean): Boolean {
        sourceTaskId = null
        val origin = if (manual && !player.isTaskRoot) player.taskId else null
        val entered = runCatching { player.enterPictureInPictureMode(params) }.getOrDefault(false)
        if (entered && origin != null && origin >= 0) {
            sourceTaskId = origin
            // Some devices reparent synchronously. Others wait for the transition callbacks.
            onTransitionToPip()
        }
        return entered
    }

    fun onTransitionToPip() {
        val origin = sourceTaskId ?: return
        if (player.isFinishing || player.isDestroyed) return
        val current = player.taskId
        if (current < 0 || current == origin) return
        val host = library.get() ?: return
        if (host.isFinishing || host.isDestroyed || host.taskId != origin || !host.isTaskRoot) return

        // A transition can temporarily block the move. Retry only at the next system callback.
        if (runCatching { host.moveTaskToBack(false) }.getOrDefault(false)) sourceTaskId = null
    }

    fun onModeChanged(inPip: Boolean) {
        if (inPip) onTransitionToPip()
        sourceTaskId = null
    }

    companion object {
        private var library = WeakReference<Activity>(null)

        fun attachLibrary(activity: Activity) {
            library = WeakReference(activity)
        }

        fun detachLibrary(activity: Activity) {
            if (library.get() === activity) library.clear()
        }
    }
}
