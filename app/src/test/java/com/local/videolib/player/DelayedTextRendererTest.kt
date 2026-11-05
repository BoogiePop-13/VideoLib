package com.local.videolib.player

import androidx.media3.exoplayer.Renderer
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class DelayedTextRendererTest {
    @Test fun `text render seek and scheduling clocks use the same delay`() {
        val calls = mutableMapOf<String, Long>()
        val delegate = Proxy.newProxyInstance(Renderer::class.java.classLoader, arrayOf(Renderer::class.java)) { _, method, args ->
            when (method.name) {
                "render", "resetPosition" -> { calls[method.name] = args[0] as Long; null }
                "getDurationToProgressUs" -> { calls[method.name] = args[0] as Long; 5000L }
                "isEnded" -> false
                else -> null
            }
        } as Renderer
        val timing = SubtitleTiming().apply { delayMs = 250; durationUs = 10_000_000 }
        val renderer = DelayedTextRenderer(delegate, timing)
        renderer.render(1_000_000, 2_000_000)
        renderer.resetPosition(2_000_000, false)
        assertEquals(750_000L, calls["render"])
        assertEquals(1_750_000L, calls["resetPosition"])
        assertEquals(5000L, renderer.getDurationToProgressUs(3_000_000, 4_000_000))
        assertEquals(2_750_000L, calls["getDurationToProgressUs"])
        assertFalse(renderer.isEnded)
        renderer.render(10_000_000, 12_000_000)
        assertTrue(renderer.isEnded)
    }
}
