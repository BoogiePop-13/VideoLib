package com.local.videolib.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.local.videolib.ui.components.ContinuousRoundedShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import com.local.videolib.ui.components.GrayTextButton as TextButton
import com.local.videolib.ui.components.GrayIconButton as IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import com.local.videolib.ui.components.LibraryPillSelectionColor
import com.local.videolib.ui.components.animateGrayColor
import com.local.videolib.ui.components.MediaPanelDialog
import dev.chrisbanes.haze.HazeState
import java.util.Locale

private data class TrackChoice(val group: Tracks.Group, val index: Int)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun PlaybackTracksDialog(player: Player, hazeState: HazeState, memory: PlaybackMemoryStore, mediaKey: String,
    delayMs: Int, delayPending: Boolean, importing: Boolean, onDelay: (Int) -> Unit, onImport: () -> Unit, onDismiss: () -> Unit) {
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var parameters by remember { mutableStateOf(player.trackSelectionParameters) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(value: Tracks) { tracks = value }
            override fun onTrackSelectionParametersChanged(value: androidx.media3.common.TrackSelectionParameters) { parameters = value }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.flatMap { group -> (0 until group.length).map { TrackChoice(group, it) } }
    val text = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.flatMap { group -> (0 until group.length).map { TrackChoice(group, it) } }
    val subtitlesOff = C.TRACK_TYPE_TEXT in parameters.disabledTrackTypes || text.none { it.group.isTrackSelected(it.index) }
    MediaPanelDialog("字幕与音轨", onDismiss, hazeState) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { TrackHeading("音轨") }
            item {
                TrackRow("自动选择", parameters.overrides.values.none { it.type == C.TRACK_TYPE_AUDIO }) {
                    player.trackSelectionParameters = parameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_AUDIO).setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false).build()
                }
            }
            if (audio.isEmpty()) item { TrackNote("此视频没有可选择的音轨") }
            itemsIndexed(audio) { number, choice ->
                val supported = choice.group.isTrackSupported(choice.index)
                TrackRow(trackLabel(choice.group.getTrackFormat(choice.index), "音轨 ${number + 1}") + if (supported) "" else "（不支持）", choice.group.isTrackSelected(choice.index), supported) {
                    player.trackSelectionParameters = selectPlaybackTrack(parameters, choice.group.mediaTrackGroup, choice.index)
                }
            }
            item { TrackHeading("字幕") }
            item { TrackRow(if (importing) "正在导入字幕…" else "导入外挂字幕", false, !importing, onImport) }
            item {
                TrackRow("关闭字幕", subtitlesOff) {
                    player.trackSelectionParameters = disablePlaybackSubtitles(parameters)
                    memory.saveSubtitlesDisabled(mediaKey, true)
                }
            }
            if (text.isEmpty()) item { TrackNote("没有内嵌字幕，可导入 SRT、VTT、ASS 或 SSA") }
            itemsIndexed(text) { number, choice ->
                val supported = choice.group.isTrackSupported(choice.index)
                TrackRow(trackLabel(choice.group.getTrackFormat(choice.index), "字幕 ${number + 1}") + if (supported) "" else "（不支持）", !subtitlesOff && choice.group.isTrackSelected(choice.index), supported) {
                    player.trackSelectionParameters = selectPlaybackTrack(parameters, choice.group.mediaTrackGroup, choice.index)
                    memory.saveSubtitlesDisabled(mediaKey, false)
                }
            }
            item { TrackHeading("字幕延迟") }
            item {
                val adjustable = !delayPending && player.isCurrentMediaItemSeekable
                val earlierColor by animateGrayColor(Color.Black.copy(alpha = if (adjustable && delayMs > -5000) 1f else 0.35f))
                val delayColor by animateGrayColor(Color.Black.copy(alpha = if (adjustable) 1f else 0.35f))
                val laterColor by animateGrayColor(Color.Black.copy(alpha = if (adjustable && delayMs < 5000) 1f else 0.35f))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = adjustable && delayMs > -5000, onClick = { onDelay(delayMs - 100) }) {
                        Icon(Icons.Default.Remove, "字幕提前 0.1 秒", tint = earlierColor)
                    }
                    TextButton(enabled = !delayPending && player.isCurrentMediaItemSeekable, onClick = { onDelay(0) }, modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.ROOT, "%+.1f 秒", delayMs / 1000f), color = delayColor)
                    }
                    IconButton(enabled = adjustable && delayMs < 5000, onClick = { onDelay(delayMs + 100) }) {
                        Icon(Icons.Default.Add, "字幕延后 0.1 秒", tint = laterColor)
                    }
                }
                TrackNote("负值提前，正值延后；点击中间数值恢复同步。")
            }
        }
    }
}

private fun trackLabel(format: Format, fallback: String): String {
    val language = format.language?.takeUnless { it.isBlank() || it == "und" }?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.SIMPLIFIED_CHINESE) }
    val title = format.label?.takeIf { it.isNotBlank() } ?: language ?: fallback
    val channels = when (format.channelCount) { 1 -> "单声道"; 2 -> "立体声"; 6 -> "5.1 声道"; 8 -> "7.1 声道"; else -> null }
    return listOfNotNull(title, channels).joinToString(" · ")
}

@Composable
private fun TrackHeading(text: String) { Text(text, style = MaterialTheme.typography.titleSmall, color = Color.Black.copy(alpha = 0.65f), modifier = Modifier.padding(start = 12.dp, top = 8.dp)) }

@Composable
private fun TrackNote(text: String) { Text(text, color = Color.Black.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }

@Composable
private fun TrackRow(title: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val selectionColor by animateGrayColor(LibraryPillSelectionColor.copy(alpha = if (selected) LibraryPillSelectionColor.alpha else 0f))
    val contentColor by animateGrayColor(Color.Black.copy(alpha = if (enabled) 1f else 0.4f))
    Row(Modifier.fillMaxWidth().clip(ContinuousRoundedShape(20.dp)).background(selectionColor)
        .clickable(enabled = enabled, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = contentColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
