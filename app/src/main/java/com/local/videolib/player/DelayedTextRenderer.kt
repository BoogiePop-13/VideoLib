package com.local.videolib.player

import android.content.Context
import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.metadata.MetadataOutput
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

internal class SubtitleTiming {
    @Volatile var delayMs: Int = 0
    @Volatile var durationUs: Long = 0
}

/** A virtual text clock, leaving the service's audio/video clocks untouched. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class DelayedTextRenderer(private val delegate: Renderer, private val timing: SubtitleTiming) : ForwardingRenderer(delegate) {
    private var lastPositionUs = Long.MIN_VALUE
    private var streamOffsetUs = 0L
    override fun enable(configuration: RendererConfiguration, formats: Array<Format>, stream: SampleStream, positionUs: Long,
        joining: Boolean, mayRenderStartOfStream: Boolean, startPositionUs: Long, offsetUs: Long, mediaPeriodId: MediaSource.MediaPeriodId) {
        lastPositionUs = positionUs
        streamOffsetUs = offsetUs
        super.enable(configuration, formats, stream, shiftedSubtitleTime(positionUs, timing.delayMs), joining, mayRenderStartOfStream, startPositionUs, offsetUs, mediaPeriodId)
    }
    override fun resetPosition(positionUs: Long, sampleStreamIsResetToKeyFrame: Boolean) {
        lastPositionUs = positionUs
        super.resetPosition(shiftedSubtitleTime(positionUs, timing.delayMs), sampleStreamIsResetToKeyFrame)
    }
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        lastPositionUs = positionUs
        super.render(shiftedSubtitleTime(positionUs, timing.delayMs), elapsedRealtimeUs)
    }
    override fun getDurationToProgressUs(positionUs: Long, elapsedRealtimeUs: Long): Long =
        super.getDurationToProgressUs(shiftedSubtitleTime(positionUs, timing.delayMs), elapsedRealtimeUs)

    override fun setCurrentStreamFinal() {
        super.setCurrentStreamFinal()
        // RendererHolder's instanceof TextRenderer special case cannot see through a forwarding renderer.
        if (delegate is TextRenderer && timing.durationUs > 0) delegate.setFinalStreamEndPositionUs(
            shiftedSubtitleTime(streamOffsetUs + timing.durationUs, timing.delayMs))
    }
    override fun isEnded(): Boolean = super.isEnded() ||
        (timing.durationUs > 0 && lastPositionUs >= streamOffsetUs && lastPositionUs - streamOffsetUs >= timing.durationUs)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class SubtitleRenderersFactory(context: Context, private val timing: SubtitleTiming) : DefaultRenderersFactory(context) {
    override fun createRenderers(handler: Handler, video: VideoRendererEventListener, audio: AudioRendererEventListener,
        text: TextOutput, metadata: MetadataOutput): Array<Renderer> = super.createRenderers(handler, video, audio, text, metadata)
        .map { if (it.trackType == C.TRACK_TYPE_TEXT) DelayedTextRenderer(it, timing) else it }.toTypedArray()
}
