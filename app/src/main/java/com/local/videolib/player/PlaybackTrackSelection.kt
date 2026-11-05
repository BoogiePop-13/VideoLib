package com.local.videolib.player

import androidx.media3.common.C
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Format
import androidx.media3.common.Tracks

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun selectPlaybackTrack(parameters: TrackSelectionParameters, group: TrackGroup, index: Int): TrackSelectionParameters =
    parameters.buildUpon().clearOverridesOfType(group.type).setTrackTypeDisabled(group.type, false)
        .setOverrideForType(TrackSelectionOverride(group, index)).build()

internal fun disablePlaybackSubtitles(parameters: TrackSelectionParameters): TrackSelectionParameters =
    parameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun importedSubtitleSelection(parameters: TrackSelectionParameters, tracks: Tracks, desiredId: String,
    audioFormat: Format?, subtitlesOff: Boolean): TrackSelectionParameters? {
    val text = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.firstNotNullOfOrNull { group ->
        (0 until group.length).firstOrNull { group.getTrackFormat(it).id == desiredId && group.isTrackSupported(it) }?.let { group to it }
    } ?: return null
    val builder = parameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitlesOff)
    if (!subtitlesOff) builder.setOverrideForType(TrackSelectionOverride(text.first.mediaTrackGroup, text.second))
    if (audioFormat != null) {
        for (group in tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }) {
            val index = (0 until group.length).firstOrNull { group.getTrackFormat(it) == audioFormat && group.isTrackSupported(it) }
            if (index != null) { builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index)); break }
        }
    }
    return builder.build()
}
