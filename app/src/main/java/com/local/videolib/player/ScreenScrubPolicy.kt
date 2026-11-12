package com.local.videolib.player

import kotlin.math.roundToLong
import kotlin.math.abs

/** Standard restores the original swipe span; fine caps it at two minutes. The slider is independent. */
internal fun screenScrubPosition(
    startMs: Long,
    dragPixels: Float,
    widthPixels: Float,
    durationMs: Long,
    fineScrubbing: Boolean = false,
): Long {
    if (durationMs <= 0) return 0
    val start = startMs.coerceIn(0, durationMs)
    if (!dragPixels.isFinite() || !widthPixels.isFinite() || widthPixels <= 0) return start
    val ratio = (dragPixels.toDouble() / widthPixels).coerceIn(-1.0, 1.0)
    val span = if (fineScrubbing) durationMs.coerceAtMost(120_000L).toDouble() else durationMs.toDouble() * 1.2
    val distance = (abs(ratio) * span).roundToLong()
    return if (ratio >= 0) start + distance.coerceAtMost(durationMs - start)
        else start - distance.coerceAtMost(start)
}
