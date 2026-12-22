package com.local.videolib.player

import android.content.res.Configuration
import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.local.videolib.R
import com.local.videolib.ui.VideoDetailsDialog
import com.local.videolib.ui.components.ContinuousPillShape
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.components.PillMenuOverlayHost
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

@Composable
@OptIn(ExperimentalLayoutApi::class)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun PlayerScreen(
    player: Player,
    retryPending: Boolean,
    initialSpeed: Float,
    longPressSpeedEnabled: Boolean,
    seekPreviewEnabled: Boolean,
    fineScrubbingEnabled: Boolean,
    onControlsVisibilityChanged: (Boolean) -> Unit,
    miniMode: Boolean = false,
    onSpeedChanged: (Float) -> Unit,
    onRotate: () -> Unit,
    onExit: () -> Unit,
    onEnterPip: () -> Unit,
    onAudioOnly: () -> Unit = {},
    subtitleImporting: Boolean = false,
    onImportSubtitle: () -> Unit,
    onSubtitleDelay: (Int, (Boolean) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hazeState = remember { HazeState() }
    val memory = remember { PlaybackMemoryStore(context) }
    val currentKey = player.currentMediaItem?.mediaId.orEmpty()
    val sourceUri = player.currentMediaItem?.let { item ->
        item.mediaMetadata.extras?.getString(PlaybackService.ARG_URI)?.let(Uri::parse) ?: item.localConfiguration?.uri
    }
    val preview = remember(sourceUri, seekPreviewEnabled) { if (seekPreviewEnabled) VideoPreviewRepository(context, sourceUri) else null }
    DisposableEffect(preview) { onDispose { preview?.close() } }
    var chapters by remember { mutableStateOf<List<VideoChapter>>(emptyList()) }
    var marks by remember { mutableStateOf<List<VideoBookmark>>(emptyList()) }
    var chaptersLoading by remember { mutableStateOf(true) }
    var marksLoading by remember { mutableStateOf(true) }
    LaunchedEffect(currentKey, sourceUri) {
        marks = withContext(Dispatchers.IO) { memory.bookmarks(currentKey) }
        marksLoading = false
        chapters = sourceUri?.let { readVideoChapters(context.applicationContext, it) }.orEmpty()
        chaptersLoading = false
    }

    var duration by remember(player) { mutableLongStateOf(player.duration.coerceAtLeast(0L)) }
    val progressTicks = remember(chapters, marks, duration) { timelineTicks(chapters, marks, duration) }
    var position by remember(player) { mutableLongStateOf(player.currentPosition.coerceAtLeast(0L)) }
    var playerErrorCode by remember(player) { mutableStateOf(player.playerError?.errorCode) }
    val errorCode = playerErrorCode.takeUnless { retryPending }
    var prepared by remember(player) { mutableStateOf(player.playbackState == Player.STATE_READY) }
    var playing by remember(player) { mutableStateOf(player.isPlaying) }
    var pausedOrEnded by remember { mutableStateOf(!player.playWhenReady || player.playbackState == Player.STATE_ENDED) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var popupVisible by remember { mutableStateOf(false) }
    var detailsVisible by remember { mutableStateOf(false) }
    var timelineVisible by remember { mutableStateOf(false) }
    var tracksVisible by remember { mutableStateOf(false) }
    var subtitleDelayMs by remember { mutableIntStateOf(memory.subtitleDelay(currentKey)) }
    var subtitleDelayPending by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(initialSpeed) }
    var boosting by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(memory.preference(currentKey).resizeMode) }
    var scrubbing by remember { mutableStateOf(false) }
    // Thumbnail decoding should not compete with the first frame of a newly opened video.
    LaunchedEffect(preview, lifecycleOwner, miniMode, duration > 0, prepared, playerErrorCode) {
        val repository = preview ?: return@LaunchedEffect
        repository.setActive(false)
        if (miniMode || !prepared || playerErrorCode != null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            repository.setActive(true)
            if (duration > 0) repository.warm(duration, player.currentPosition)
            try { awaitCancellation() } finally { repository.setActive(false) }
        }
    }
    DisposableEffect(preview, scrubbing) {
        onDispose { if (scrubbing) preview?.deactivate() }
    }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var hint by remember { mutableStateOf<String?>(null) }

    val showControls = !miniMode && errorCode == null && (controlsVisible || pausedOrEnded) &&
        !detailsVisible && !timelineVisible && !tracksVisible
    LaunchedEffect(showControls) { onControlsVisibilityChanged(showControls) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                duration = player.duration.coerceAtLeast(0L)
                if (!scrubbing) position = player.currentPosition
                playing = player.isPlaying
                playerErrorCode = player.playerError?.errorCode
                if (player.playbackState == Player.STATE_READY) prepared = true
                pausedOrEnded = !player.playWhenReady || player.playbackState == Player.STATE_ENDED
            }
            override fun onPlaybackParametersChanged(parameters: androidx.media3.common.PlaybackParameters) {
                if (!boosting) speed = parameters.speed
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player, lifecycleOwner, showControls, timelineVisible, scrubbing, playing, miniMode) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            duration = player.duration.coerceAtLeast(0L)
            if (!scrubbing) position = player.currentPosition
            if (!playing || scrubbing || miniMode || !(showControls || timelineVisible)) return@repeatOnLifecycle
            while (isActive) {
                position = player.currentPosition
                delay(250)
            }
        }
    }

    LaunchedEffect(miniMode) {
        if (miniMode) {
            controlsVisible = false
            locked = false
            timelineVisible = false
            tracksVisible = false
        }
    }

    LaunchedEffect(controlsVisible, playing, scrubbing, locked, popupVisible, detailsVisible, timelineVisible, tracksVisible) {
        if (controlsVisible && playing && !scrubbing && !locked && !popupVisible && !detailsVisible && !timelineVisible && !tracksVisible) {
            delay(3500)
            controlsVisible = false
        }
    }

    LaunchedEffect(hint) {
        if (hint != null) {
            delay(1200)
            hint = null
        }
    }

    fun toggleControls() {
        if (!controlsVisible) {
            duration = player.duration.coerceAtLeast(0L)
            if (!scrubbing) position = player.currentPosition
        }
        controlsVisible = !controlsVisible
    }

    fun applySpeed(value: Float, persist: Boolean = true) {
        speed = value
        player.setPlaybackSpeed(value)
        if (persist) onSpeedChanged(value)
    }

    fun seekBy(deltaMs: Long) {
        val target = (player.currentPosition + deltaMs)
            .coerceIn(0L, if (duration > 0) duration else Long.MAX_VALUE)
        player.seekTo(target)
        position = target
    }

    fun togglePlayback() {
        if (player.isPlaying) player.pause() else player.resumeVideo()
        controlsVisible = true
    }

    if (detailsVisible && !miniMode) {
        val item = player.currentMediaItem
        val source = item?.mediaMetadata?.extras?.getString(PlaybackService.ARG_URI)
            ?: item?.localConfiguration?.uri?.toString()
        if (source != null) VideoDetailsDialog(Uri.parse(source), item?.mediaMetadata?.title?.toString().orEmpty(),
            { detailsVisible = false }, hazeState = hazeState)
    }

    if (timelineVisible && !miniMode) {
        PlaybackTimelineDialog(currentKey, duration, position,
            player.isCurrentMediaItemSeekable, { player.currentPosition }, memory, hazeState,
            chapters = chapters, loadingChapters = chaptersLoading, marks = marks, loadingMarks = marksLoading,
            onBookmarksChanged = { marks = it },
            onSeek = { target ->
                player.seekTo(target.coerceIn(0, duration.coerceAtLeast(0)))
                position = player.currentPosition
                controlsVisible = true
                timelineVisible = false
            }, onDismiss = { timelineVisible = false; controlsVisible = true })
    }

    if (tracksVisible && !miniMode) {
        PlaybackTracksDialog(player, hazeState, memory, currentKey, subtitleDelayMs, subtitleDelayPending, subtitleImporting,
            onDelay = { requested ->
                if (!subtitleDelayPending) {
                    subtitleDelayPending = true
                    val value = clampSubtitleDelay(requested)
                    onSubtitleDelay(value) { success ->
                        if (success) subtitleDelayMs = value
                        subtitleDelayPending = false
                    }
                }
            }, onImport = { tracksVisible = false; onImportSubtitle() },
            onDismiss = { tracksVisible = false; controlsVisible = true })
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun seekToFraction(fraction: Float) {
        if (duration <= 0) return
        val target = (fraction.toDouble() * duration).toLong().coerceIn(0L, duration)
        player.seekTo(target)
        position = target
    }

    PillMenuOverlayHost(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize().hazeSource(hazeState),
            factory = { ctx ->
                // Haze's video sample uses TextureView so the source contains the video pixels.
                // https://github.com/chrisbanes/haze/blob/1.6.10/sample/shared/src/androidMain/kotlin/dev/chrisbanes/haze/sample/ExoPlayerSample.kt
                (LayoutInflater.from(ctx).inflate(R.layout.player_surface, null, false) as PlayerView).apply {
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    this.player = player
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            onRelease = { view -> view.player = null },
            update = { view ->
                view.player = player
                view.resizeMode = resizeMode
            },
        )

        val failure = errorCode
        if (failure != null && !miniMode) {
            PlaybackProblemPanel(playbackProblem(failure), hazeState, onRetry = {
                controlsVisible = true
                player.resumeVideo()
            }, onExit = onExit)
        }
        if (!miniMode && failure == null) {
        // 手势层：只覆盖状态栏与导航栏之间的区域
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
                .padding(bottom = 8.dp)
                .pointerInput(longPressSpeedEnabled, locked, duration) {
                    detectTapGestures(
                        onPress = {
                            val restoreSpeed = speed
                            try {
                                tryAwaitRelease()
                            } finally {
                                if (boosting) {
                                    player.setPlaybackSpeed(restoreSpeed)
                                    boosting = false
                                }
                            }
                        },
                        onTap = { toggleControls() },
                        onDoubleTap = { offset ->
                            if (!locked) {
                                when {
                                    offset.x < size.width / 3f -> seekBy(-10_000L)
                                    offset.x >= size.width * 2f / 3f -> seekBy(10_000L)
                                    else -> togglePlayback()
                                }
                            }
                        },
                        // One recognizer consumes the long press, so release cannot become a tap.
                        onLongPress = if (longPressSpeedEnabled && !locked) {
                            {
                                boosting = true
                                player.setPlaybackSpeed(2f)
                            }
                        } else null,
                    )
                }
                .pointerInput(locked, duration, fineScrubbingEnabled) {
                    if (locked) return@pointerInput
                    var basePosition = 0L
                    var dragTotal = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            if (duration > 0) {
                                basePosition = player.currentPosition.coerceIn(0, duration)
                                dragTotal = 0f
                                scrubFraction = (basePosition.toDouble() / duration).toFloat()
                                scrubbing = true
                            }
                        },
                        onDragEnd = {
                            if (scrubbing) {
                                seekToFraction(scrubFraction)
                            }
                            scrubbing = false
                        },
                        onDragCancel = { scrubbing = false },
                    ) { _, dragAmount ->
                        if (duration > 0) {
                            dragTotal += dragAmount
                            val target = screenScrubPosition(
                                basePosition, dragTotal, size.width.toFloat(), duration,
                                fineScrubbing = fineScrubbingEnabled,
                            )
                            scrubFraction = (target.toDouble() / duration).toFloat()
                        }
                    }
                }
                .playerLevelGestures(context, locked) { hint = it },
        )

        if (scrubbing && duration > 0 && !controlsVisible && playing) {
            val target = (scrubFraction.toDouble() * duration).toLong()
            PlayerGestureSeekPreview(preview, target, hazeState)
        }

        hint?.let { text ->
            PlayerHintPill(hazeState, text, Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).padding(top = 72.dp))
        }

        if (subtitleImporting) PlayerHintPill(hazeState, "正在导入字幕…", Modifier.align(Alignment.Center))

        if (boosting) {
            val topPadding = if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) 16.dp else 56.dp
            PlayerHintPill(hazeState, "2X",
                Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).padding(top = topPadding))
        }

        AnimatedVisibility(
            // A seek can briefly buffer without pausing; buffering must not reveal the controls.
            visible = showControls,
            enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f))) {
                val shownPosition = if (scrubbing && duration > 0) (scrubFraction.toDouble() * duration).toLong() else position
                PlayerControls(
                    hazeState = hazeState,
                    title = player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty().ifBlank { "视频" },
                    position = shownPosition, duration = duration, playing = playing,
                    ticks = progressTicks,
                    scrubbing = scrubbing, preview = preview,
                    ended = player.playbackState == Player.STATE_ENDED, locked = locked,
                    speed = if (boosting) 2f else speed, resizeMode = resizeMode,
                    onPlayPause = ::togglePlayback,
                    onScrub = { value -> scrubbing = true; scrubFraction = value; controlsVisible = true },
                    onScrubFinished = { if (scrubbing) seekToFraction(scrubFraction); scrubbing = false },
                    onSpeed = { applySpeed(it) }, onResize = { resizeMode = it; memory.saveResizeMode(currentKey, it) },
                    onAudio = onAudioOnly, onPip = onEnterPip, onRotate = onRotate,
                    onLock = { locked = it }, onDetails = { detailsVisible = true },
                    onTimeline = { timelineVisible = true },
                    onTracks = { tracksVisible = true },
                    onPopupVisible = { popupVisible = it },
                )
            }
        }
        }
    }
}

@Composable
internal fun PlayerHintPill(hazeState: HazeState, text: String, modifier: Modifier = Modifier) {
    LibraryPillSurface(hazeState, ContinuousPillShape, modifier.width(IntrinsicSize.Max).height(IntrinsicSize.Min)) {
        Text(text, color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
    }
}

internal fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
