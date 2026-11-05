package com.local.videolib.player

internal data class TimelineTick(val fraction: Float, val bookmark: Boolean)

internal fun timelineTicks(chapters: List<VideoChapter>, marks: List<VideoBookmark>, duration: Long): List<TimelineTick> {
    if (duration <= 0) return emptyList()
    return (chapters.filter { it.positionMs in 0..duration }.map { TimelineTick((it.positionMs.toDouble() / duration).toFloat(), false) } +
        marks.filter { it.positionMs in 0..duration }.map { TimelineTick((it.positionMs.toDouble() / duration).toFloat(), true) }).sortedBy { it.fraction }
}

internal fun compactTimelineTicks(ticks: List<TimelineTick>, width: Float): List<TimelineTick> {
    if (width <= 0 || !width.isFinite()) return emptyList()
    val bins = linkedMapOf<Int, TimelineTick>()
    ticks.filter { it.fraction.isFinite() && it.fraction in 0f..1f }.forEach { tick ->
        val bin = (tick.fraction * width / 3).toInt()
        if (bins[bin]?.bookmark != true) bins[bin] = tick
    }
    return bins.values.toList()
}
