package com.local.videolib.player


import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import com.local.videolib.ui.components.ContinuousPillShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.*
import com.local.videolib.ui.components.GrayIconButton as IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.AspectRatioFrameLayout
import com.local.videolib.R
import com.local.videolib.ui.components.LibraryDropdownMenu
import com.local.videolib.ui.components.LibraryDropdownMenuItem
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.components.LibraryPillSelectionColor
import com.local.videolib.ui.components.animateGrayColor
import com.local.videolib.ui.components.rememberPillMenuMorphState
import dev.chrisbanes.haze.HazeState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun PlayerControls(
    hazeState: HazeState,
    title: String,
    position: Long,
    duration: Long,
    ticks: List<TimelineTick>,
    scrubbing: Boolean,
    preview: VideoPreviewRepository?,
    playing: Boolean,
    ended: Boolean,
    locked: Boolean,
    speed: Float,
    resizeMode: Int,
    pipEnabled: Boolean,
    onPlayPause: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onSpeed: (Float) -> Unit,
    onResize: (Int) -> Unit,
    onAudio: () -> Unit,
    onPip: () -> Unit,
    onRotate: () -> Unit,
    onLock: (Boolean) -> Unit,
    onDetails: () -> Unit,
    onTimeline: () -> Unit,
    onTracks: () -> Unit,
    onPopupVisible: (Boolean) -> Unit,
) {
    var menu by remember { mutableStateOf<String?>(null) }
    val moreMorph = rememberPillMenuMorphState()
    SideEffect { onPopupVisible(menu != null) }
    DisposableEffect(Unit) { onDispose { onPopupVisible(false) } }
    val foreground = Color.Black
    val pipTint by animateGrayColor(foreground.copy(alpha = if (pipEnabled) 1f else 0.3f))
    val videoForeground = Color.White
    val fraction = if (duration > 0) (position.toDouble() / duration).toFloat().coerceIn(0f, 1f) else 0f

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))) {
        val compact = maxHeight < 460.dp
        val narrow = maxWidth < 360.dp
        val landscape = maxWidth > maxHeight
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, modifier = Modifier.weight(1f).offset(y = (-16).dp), color = videoForeground,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!locked) Box(Modifier.offset(y = (-8).dp).width(104.dp).height(48.dp), contentAlignment = Alignment.Center) {
                LibraryPillSurface(hazeState, ContinuousPillShape, Modifier.fillMaxWidth().height(44.dp), morphState = moreMorph, morphExpanded = menu == "more") {
                Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onAudio) {
                    Icon(painterResource(R.drawable.ic_lucide_headphones), "音频播放", tint = foreground, modifier = Modifier.size(23.dp))
                }
                Box {
                    IconButton(onClick = { menu = "more" }) { Icon(Icons.Default.MoreVert, "更多", tint = foreground) }
                    LibraryDropdownMenu(expanded = menu == "more", onDismissRequest = { menu = null }, hazeState = hazeState, morphState = moreMorph) {
                        LibraryDropdownMenuItem("视频详情", pillStyle = true) { menu = null; onDetails() }
                        LibraryDropdownMenuItem("章节与标记", pillStyle = true) { menu = null; onTimeline() }
                        LibraryDropdownMenuItem("字幕与音轨", pillStyle = true) { menu = null; onTracks() }
                    }
                }
                }
                }
            }
        }

        Box(Modifier.align(Alignment.Center).size(64.dp).clip(ContinuousPillShape)
            .background(Color.Black.copy(alpha = 0.25f))
            .combinedClickable(enabled = !locked, role = Role.Button, onClick = onPlayPause, onDoubleClick = onPlayPause),
            contentAlignment = Alignment.Center) {
            if (ended) Icon(painterResource(R.drawable.ic_lucide_reset), "重新播放", tint = videoForeground, modifier = Modifier.size(36.dp))
            else Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "暂停" else "播放",
                tint = videoForeground, modifier = Modifier.size(44.dp))
        }

        PlayerBottomControlsLayout(
            compact = compact, landscape = landscape, showProgress = !locked,
            labels = { progressOffset ->
                Row(Modifier.fillMaxWidth().offset(y = progressOffset + if (compact) 14.dp else 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(controlTime(position), color = videoForeground, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(controlTime(duration), color = videoForeground, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            },
            progress = {
                Slider(value = fraction, enabled = duration > 0, onValueChange = onScrub, onValueChangeFinished = onScrubFinished,
                    modifier = Modifier.fillMaxSize(),
                    thumb = { Box(Modifier.size(20.dp).background(videoForeground, ContinuousPillShape)) },
                    track = { state ->
                        Box(Modifier.fillMaxWidth().height(4.dp)) {
                            Box(Modifier.fillMaxSize().clip(ContinuousPillShape).background(videoForeground.copy(alpha = 0.35f)))
                            Box(Modifier.fillMaxWidth(state.coercedValueAsFraction).height(4.dp).clip(ContinuousPillShape).background(videoForeground))
                            Canvas(Modifier.matchParentSize()) {
                                compactTimelineTicks(ticks, size.width / density).forEach { tick ->
                                    val point = Offset(tick.fraction * size.width, size.height / 2)
                                    if (tick.bookmark) {
                                        drawRoundRect(Color.Black.copy(alpha = 0.6f), point - Offset(3.dp.toPx(), 8.dp.toPx()), Size(6.dp.toPx(), 16.dp.toPx()), CornerRadius(3.dp.toPx()))
                                        drawRoundRect(videoForeground, point - Offset(1.5.dp.toPx(), 6.dp.toPx()), Size(3.dp.toPx(), 12.dp.toPx()), CornerRadius(1.5.dp.toPx()))
                                        drawCircle(Color.Black.copy(alpha = 0.6f), 4.dp.toPx(), point)
                                        drawCircle(videoForeground, 2.5.dp.toPx(), point)
                                    } else drawLine(videoForeground.copy(alpha = 0.7f), point - Offset(0f, 4.dp.toPx()), point + Offset(0f, 4.dp.toPx()), 1.5.dp.toPx())
                                }
                            }
                        }
                    }, colors = SliderDefaults.colors(thumbColor = videoForeground, activeTrackColor = videoForeground, inactiveTrackColor = videoForeground.copy(alpha = 0.35f)))
                if (scrubbing) {
                    ProgressSeekPreview(preview, position, hazeState, fraction)
                }
            },
            controls = {
                Box(Modifier.offset(y = if (landscape) 4.dp else 0.dp).widthIn(max = 420.dp).fillMaxWidth(if (locked) 0.25f else if (narrow) 1f else 0.94f).height(56.dp),
                    contentAlignment = Alignment.Center) {
                    LibraryPillSurface(hazeState, ContinuousPillShape, Modifier.fillMaxWidth().height(52.dp)) { }
                    CompositionLocalProvider(LocalContentColor provides foreground) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    if (locked) {
                        IconButton(onClick = { onLock(false) }) { Icon(Icons.Default.LockOpen, "解锁", tint = foreground) }
                    } else {
                        Box {
                            IconButton(onClick = { menu = "fit" }) { Icon(Icons.Default.FitScreen, "适应屏幕", tint = foreground) }
                            PlayerPopup(hazeState, menu == "fit", { menu = null }, above = true) {
                                listOf("适应屏幕" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
                                    "拉伸填满" to AspectRatioFrameLayout.RESIZE_MODE_FILL,
                                    "裁剪填满" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM).forEach { (label, mode) ->
                                    LibraryDropdownMenuItem(label, selected = resizeMode == mode, pillStyle = true) {
                                        onResize(mode); menu = null
                                    }
                                }
                            }
                        }
                        IconButton(onClick = onPip, enabled = pipEnabled) {
                            Icon(painterResource(R.drawable.ic_lucide_pip), "小窗播放", tint = pipTint, modifier = Modifier.size(23.dp))
                        }
                        Box {
                            IconButton(onClick = { menu = "speed" }, modifier = Modifier.semantics { contentDescription = "倍数 ${formatPlayerSpeed(speed)}" }) {
                                Text(formatPlayerSpeed(speed), color = foreground, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                    modifier = Modifier.clip(ContinuousPillShape).background(LibraryPillSelectionColor).padding(horizontal = 7.dp, vertical = 6.dp))
                            }
                            PlayerPopup(hazeState, menu == "speed", { menu = null }, above = true) {
                                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                                    LibraryDropdownMenuItem("倍数 ${formatPlayerSpeed(value)}", selected = value == speed, pillStyle = true) {
                                        onSpeed(value); menu = null
                                    }
                                }
                            }
                        }
                        IconButton(onClick = onRotate) { Icon(Icons.Default.ScreenRotation, "旋转", tint = foreground) }
                        IconButton(onClick = { onLock(true) }) { Icon(Icons.Default.Lock, "锁定", tint = foreground) }
                    }
                    }
                    }
                }
            },
        )
    }
}

/** Both preview modes use the actual progress-bar layout, including its reserved tool height. */
@Composable
private fun BoxScope.PlayerBottomControlsLayout(
    compact: Boolean,
    landscape: Boolean,
    showProgress: Boolean = true,
    labels: @Composable (Dp) -> Unit = {},
    progress: @Composable BoxWithConstraintsScope.() -> Unit,
    controls: @Composable BoxScope.() -> Unit = {},
) {
    val progressOffset = if (landscape) 12.dp else 20.dp
    Column(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars)
        .then(if (landscape) Modifier else Modifier.widthIn(max = 640.dp))
        .fillMaxWidth().padding(horizontal = 28.dp, vertical = if (compact) 4.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (showProgress) {
            labels(progressOffset)
            BoxWithConstraints(Modifier.offset(y = progressOffset).fillMaxWidth().height(if (compact) 36.dp else 48.dp), content = progress)
            Spacer(Modifier.height(if (compact) 4.dp else 16.dp))
        }
        Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center, content = controls)
    }
}

@Composable
internal fun PlayerGestureSeekPreview(preview: VideoPreviewRepository?, positionMs: Long, hazeState: HazeState) {
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))) {
        PlayerBottomControlsLayout(compact = maxHeight < 460.dp, landscape = maxWidth > maxHeight,
            progress = {
                ProgressSeekPreview(preview, positionMs, hazeState)
            },
        )
    }
}

@Composable
private fun BoxWithConstraintsScope.ProgressSeekPreview(preview: VideoPreviewRepository?, positionMs: Long, hazeState: HazeState, fraction: Float? = null) {
    val left = if (fraction == null) (maxWidth - 168.dp) / 2 else (maxWidth - 20.dp) * fraction + 10.dp - 84.dp
    val previewLeft = left.coerceIn(0.dp, (maxWidth - 168.dp).coerceAtLeast(0.dp))
    val previewModifier = Modifier.offset(x = previewLeft, y = (-132).dp).wrapContentSize(Alignment.TopStart, unbounded = true)
    if (preview != null) {
        VideoSeekPreview(preview, positionMs, hazeState, previewModifier)
    } else {
        Box(previewModifier.width(168.dp).height(124.dp), contentAlignment = Alignment.BottomCenter) {
            PlayerHintPill(hazeState, formatTime(positionMs))
        }
    }
}

@Composable
private fun PlayerPopup(hazeState: HazeState, expanded: Boolean, onDismiss: () -> Unit, above: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    LibraryDropdownMenu(expanded = expanded, onDismissRequest = onDismiss, hazeState = hazeState,
        aboveAnchor = above, content = content)
}

internal fun formatPlayerSpeed(value: Float): String {
    val rounded = kotlin.math.round(value * 100) / 100
    return if (rounded % 1f == 0f) "${rounded.toInt()}X" else "${rounded}X"
}

private fun controlTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
    else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}
