package com.local.videolib.player

object ExternalVideoPolicy {
    fun accepts(action: String?, scheme: String?, authority: String?, mime: String?): Boolean =
        action == "android.intent.action.VIEW" && scheme == "content" && !authority.isNullOrBlank() &&
            mime?.startsWith("video/", ignoreCase = true) == true

    fun mediaKey(uri: String): String = "external:$uri"
}
