package com.local.videolib.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import org.junit.Assert.*
import org.junit.Test

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlaybackTrackSelectionTest {
    @Test fun `replacement subtitle waits for the new source and restores selected audio`() {
        val oldText = TrackGroup("old", Format.Builder().setId("external-old").setSampleMimeType("text/vtt").build())
        val newText = TrackGroup("new", Format.Builder().setId("external-new").setSampleMimeType("text/vtt").build())
        val audioFormat = Format.Builder().setId("audio-2").setSampleMimeType("audio/mp4a-latm").setLanguage("en").build()
        val audio = TrackGroup("audio", audioFormat)
        fun group(value: TrackGroup) = Tracks.Group(value, false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(false))
        val parameters = TrackSelectionParameters.DEFAULT.buildUpon().build()
        assertNull(importedSubtitleSelection(parameters, Tracks.EMPTY, "external-new", audioFormat, false))
        assertNull(importedSubtitleSelection(parameters, Tracks(listOf(group(oldText), group(audio))), "external-new", audioFormat, false))
        val restored = importedSubtitleSelection(parameters, Tracks(listOf(group(newText), group(audio))), "external-new", audioFormat, false)!!
        assertTrue(restored.overrides.containsKey(audio))
        assertTrue(restored.overrides.containsKey(newText))
        val disabled = importedSubtitleSelection(parameters, Tracks(listOf(group(newText), group(audio))), "external-new", audioFormat, true)!!
        assertTrue(C.TRACK_TYPE_TEXT in disabled.disabledTrackTypes)
        assertTrue(disabled.overrides.containsKey(audio))
    }

    @Test fun `selecting or disabling subtitles leaves selected audio untouched`() {
        val audio = TrackGroup("audio", Format.Builder().setSampleMimeType("audio/mp4a-latm").build())
        val text = TrackGroup("text", Format.Builder().setSampleMimeType("text/vtt").build())
        val initial = TrackSelectionParameters.DEFAULT_WITHOUT_CONTEXT.buildUpon()
            .setOverrideForType(TrackSelectionOverride(audio, 0)).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
        val selected = selectPlaybackTrack(initial, text, 0)
        assertFalse(C.TRACK_TYPE_TEXT in selected.disabledTrackTypes)
        assertTrue(selected.overrides.containsKey(audio))
        assertTrue(selected.overrides.containsKey(text))
        val disabled = disablePlaybackSubtitles(selected)
        assertTrue(C.TRACK_TYPE_TEXT in disabled.disabledTrackTypes)
        assertTrue(disabled.overrides.containsKey(audio))
        assertFalse(disabled.overrides.containsKey(text))
    }
}
