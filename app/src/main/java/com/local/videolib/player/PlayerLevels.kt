package com.local.videolib.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun initialBrightness(windowValue: Float, systemValue: Int?): Float = when {
    windowValue in 0f..1f -> windowValue
    systemValue != null && systemValue >= 0 -> (systemValue / 255f).coerceIn(1f / 255, 1f)
    else -> 0.5f
}

private fun Activity.startBrightness(): Float {
    val current = window.attributes.screenBrightness
    val system = if (current >= 0f) null else runCatching {
        Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    }.getOrNull()
    return initialBrightness(current, system)
}

internal class VolumeDrag(private val start: Int, val maximum: Int) {
    private var last = start
    fun update(fraction: Float, set: (Int) -> Unit): Int {
        val step = (start + fraction * maximum).roundToInt().coerceIn(0, maximum)
        if (step != last) {
            set(step)
            last = step
        }
        return step
    }
}

internal fun Modifier.playerLevelGestures(context: Context, locked: Boolean, hint: (String) -> Unit) =
    pointerInput(context, locked) {
        if (locked) return@pointerInput
        val activity = context as? Activity
        val audio = context.getSystemService(AudioManager::class.java)
        var brightnessSide = false
        var totalDrag = 0f
        var initial = 0.5f
        var volume: VolumeDrag? = null
        detectVerticalDragGestures(onDragStart = { offset ->
            brightnessSide = offset.x < size.width / 2f
            totalDrag = 0f
            if (brightnessSide) initial = activity?.startBrightness() ?: 0.5f
            else volume = audio?.let {
                VolumeDrag(it.getStreamVolume(AudioManager.STREAM_MUSIC),
                    it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1))
            }
        }) { _, amount ->
            totalDrag += amount
            if (abs(totalDrag) < 24f || size.height <= 0) return@detectVerticalDragGestures
            val fraction = (-totalDrag / (size.height * 0.6f)).coerceIn(-1f, 1f)
            if (brightnessSide) {
                val target = (initial + fraction).coerceIn(minOf(initial, 0.05f), 1f)
                val window = activity?.window ?: return@detectVerticalDragGestures
                val params = window.attributes
                if (params.screenBrightness != target) {
                    params.screenBrightness = target
                    window.attributes = params
                }
                hint("亮度 ${(target * 100).roundToInt()}%")
            } else {
                val drag = volume ?: return@detectVerticalDragGestures
                val step = drag.update(fraction) {
                    audio?.setStreamVolume(AudioManager.STREAM_MUSIC, it, AudioManager.FLAG_SHOW_UI)
                }
                hint("音量 ${step * 100 / drag.maximum}%")
            }
        }
    }
