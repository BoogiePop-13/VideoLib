package com.local.videolib.data

/** New scenario flags default to true to preserve the existing master switch behavior. */
data class BackgroundPlaybackOptions(
    val enabled: Boolean = false,
    val continueOnReturn: Boolean = true,
    val continueOnHome: Boolean = true,
    val continueOnScreenOff: Boolean = true,
)
