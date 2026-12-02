package com.local.videolib.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.util.Rational
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.ClipData
import android.net.Uri
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Bundle
import android.os.PowerManager
import android.widget.Toast
import android.view.WindowManager
import android.view.LayoutInflater
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import com.local.videolib.ui.components.ContinuousPillShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.VideoItem
import com.local.videolib.R
import com.local.videolib.ui.VideoDetailsDialog
import com.local.videolib.ui.components.LibraryPillSurface
import com.local.videolib.ui.components.PillMenuOverlayHost
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.local.videolib.ui.theme.VideoLibTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.google.common.util.concurrent.ListenableFuture
import kotlin.math.abs
import kotlin.math.roundToInt

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private var player by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private lateinit var prefs: PrefsStore
    private var pendingOpen: Intent? = null
    private var openRequestSerial = 0
    private var activityVisible = false
    private var audioOnlyRequested = false
    private var exitReason = PlaybackExitReason.HOME
    private var mediaKey by mutableStateOf("")
    private var playerControlsVisible = false
    private var longPressSpeedEnabled by mutableStateOf(true)
    private var seekPreviewEnabled by mutableStateOf(true)
    private var fineScrubbingEnabled by mutableStateOf(false)
    private var subtitleImporting by mutableStateOf(false)
    private var pickingSubtitle = false
    private var resumeAfterSubtitlePicker = false
    private var subtitlePickerKey = ""
    private val subtitlePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pickingSubtitle = false
        if (activityVisible) resumeAfterSubtitlePicker()
        if (uri != null) importSubtitle(uri, subtitlePickerKey)
    }

    private var pipMode by mutableStateOf(false)
    private var pipEntryPending = false
    private var lastPipActionsPlaying: Boolean? = null

    private val playerListener = object : Player.Listener {
        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            Toast.makeText(this@PlayerActivity, "视频无法播放，文件可能已失效或格式不受支持", Toast.LENGTH_LONG).show()
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePipActions()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaKey = mediaItem?.mediaId.orEmpty()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pickingSubtitle = savedInstanceState?.getBoolean("picking_subtitle") ?: false
        resumeAfterSubtitlePicker = savedInstanceState?.getBoolean("resume_after_subtitle") ?: false
        subtitlePickerKey = savedInstanceState?.getString("subtitle_picker_key").orEmpty()
        if (intent.getStringExtra(EXTRA_URI) == null && intent.action != PlaybackService.ACTION_RESUME) {
            finish()
            return
        }
        prefs = PrefsStore(applicationContext)
        seekPreviewEnabled = prefs.seekPreviewEnabled
        fineScrubbingEnabled = prefs.fineScrubbingEnabled
        pendingOpen = intent.takeIf { it.hasExtra(EXTRA_URI) }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leavePlayer()
        })

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        updatePlayerStatusBar()

        PipActions.onRewind = {
            player?.seekBack()
        }
        PipActions.onForward = {
            player?.seekForward()
        }
        PipActions.onTogglePlay = {
            player?.let { if (it.isPlaying) it.pause() else it.play() }
        }

        setContent {
            VideoLibTheme {
                val controller = player
                if (controller == null) {
                    Box(Modifier.fillMaxSize().background(Color.Black))
                } else {
                    key(mediaKey) {
                        PlayerScreen(
                            player = controller,
                            initialSpeed = controller.playbackParameters.speed,
                            longPressSpeedEnabled = longPressSpeedEnabled,
                            seekPreviewEnabled = seekPreviewEnabled,
                            fineScrubbingEnabled = fineScrubbingEnabled,
                            onControlsVisibilityChanged = ::onPlayerControlsVisibilityChanged,
                            onSpeedChanged = { PlaybackMemoryStore(applicationContext).saveSpeed(mediaKey, it) },
                            onRotate = { rotate() },
                            miniMode = pipMode,
                            onEnterPip = ::enterPipMode,
                            onAudioOnly = { enterAudioMode() },
                            subtitleImporting = subtitleImporting,
                            onImportSubtitle = { pickSubtitle() },
                            onSubtitleDelay = { delay, result ->
                                sendCommand(PlaybackService.COMMAND_SUBTITLE_DELAY, Bundle().apply {
                                    putString(PlaybackService.ARG_MEDIA_KEY, controller.currentMediaItem?.mediaId)
                                    putInt(PlaybackService.ARG_SUBTITLE_DELAY, delay)
                                }) { code ->
                                    result(code == SessionResult.RESULT_SUCCESS)
                                    if (code != SessionResult.RESULT_SUCCESS) Toast.makeText(this@PlayerActivity, "字幕延迟调整失败，请重试", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
            }
        }
        // The UI connects to the service-owned player, preserving background playback.
        // https://developer.android.com/media/media3/session/connect-to-media-app
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (!isDestroyed) {
                runCatching { future.get() }.onSuccess { controller ->
                    player = controller
                    mediaKey = controller.currentMediaItem?.mediaId.orEmpty()
                    controller.addListener(playerListener)
                    if (activityVisible) openPendingOrResume()
                    if (activityVisible) resumeAfterSubtitlePicker()
                }.onFailure {
                    Toast.makeText(this, "无法连接播放器，请重新打开视频", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun onPlayerControlsVisibilityChanged(visible: Boolean) {
        if (playerControlsVisible == visible) return
        playerControlsVisible = visible
        updatePlayerStatusBar()
    }

    private fun updatePlayerStatusBar() {
        if (isFinishing || isDestroyed || isInPictureInPictureMode) return
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            if (playerControlsVisible) show(WindowInsetsCompat.Type.statusBars())
            else hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) updatePlayerStatusBar()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (activityVisible) updatePlayerStatusBar()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingOpen = intent.takeIf { it.hasExtra(EXTRA_URI) }
        if (activityVisible) openPendingOrResume()
    }

    private fun openPendingOrResume() {
        val controller = player ?: return
        audioOnlyRequested = false
        val request = pendingOpen
        pendingOpen = null
        if (request != null) {
            val serial = ++openRequestSerial
            val id = request.getLongExtra(EXTRA_ID, -1L)
            val external = request.getBooleanExtra(EXTRA_EXTERNAL, false)
            if (external) {
                // A service-scoped URI grant keeps playback readable when the forwarding Activity finishes.
                // https://developer.android.com/reference/android/content/Intent#FLAG_GRANT_READ_URI_PERMISSION
                try {
                    val uri = requireNotNull(request.data)
                    startService(Intent(this, PlaybackService::class.java).setAction(PlaybackService.ACTION_HOLD_URI)
                        .setData(uri).apply { clipData = ClipData.newRawUri("video", uri) }
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                } catch (_: Exception) {
                    Toast.makeText(this, "无法保留视频读取权限，请从原应用重新打开", Toast.LENGTH_LONG).show()
                    finish(); return
                }
            }
            sendCommand(PlaybackService.COMMAND_OPEN, Bundle().apply {
                putString(PlaybackService.ARG_URI, request.getStringExtra(EXTRA_URI))
                putLong(PlaybackService.ARG_ID, id)
                putBoolean(PlaybackService.ARG_EXTERNAL, external)
                putString(PlaybackService.ARG_TITLE, request.getStringExtra(EXTRA_TITLE))
            }) { result ->
                if (serial != openRequestSerial) return@sendCommand
                if (result != SessionResult.RESULT_SUCCESS) {
                    Toast.makeText(this, "无法打开视频，请检查文件及读取权限", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        } else {
            sendVisibility(true) {
                if (player?.currentMediaItem == null) finish()
            }
        }
    }

    private fun sendCommand(action: String, args: Bundle = Bundle.EMPTY, onResult: (Int) -> Unit = {}) {
        val controller = player ?: return
        val future = controller.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        future.addListener({
            if (!isDestroyed) {
                onResult(runCatching { future.get().resultCode }.getOrDefault(SessionError.ERROR_UNKNOWN))
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun sendVisibility(
        visible: Boolean,
        reason: PlaybackExitReason = PlaybackExitReason.HOME,
        onResult: (Int) -> Unit = {},
    ) {
        sendCommand(PlaybackService.COMMAND_VISIBILITY, Bundle().apply {
            putBoolean(PlaybackService.ARG_VISIBLE, visible)
            putString(PlaybackService.ARG_EXIT_REASON, reason.name)
        }, onResult)
    }

    private fun leavePlayer() {
        exitReason = PlaybackExitReason.RETURN
        finish()
    }

    private fun enterAudioMode() {
        audioOnlyRequested = true
        sendCommand(PlaybackService.COMMAND_AUDIO) { result ->
            if (result == SessionResult.RESULT_SUCCESS) {
                if (activityVisible) moveTaskToBack(true)
            } else {
                audioOnlyRequested = false
                Toast.makeText(this, if (result == SessionError.ERROR_NOT_SUPPORTED) "此视频没有可播放的音轨" else "无法启动音频播放", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        activityVisible = true
        exitReason = PlaybackExitReason.HOME
        if (player != null) openPendingOrResume()
    }

    override fun onResume() {
        super.onResume()
        if (!isInPictureInPictureMode) pipEntryPending = false
        updatePlayerStatusBar()
        longPressSpeedEnabled = prefs.longPressSpeedEnabled
        seekPreviewEnabled = prefs.seekPreviewEnabled
        fineScrubbingEnabled = prefs.fineScrubbingEnabled
        resumeAfterSubtitlePicker()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("picking_subtitle", pickingSubtitle)
        outState.putBoolean("resume_after_subtitle", resumeAfterSubtitlePicker)
        outState.putString("subtitle_picker_key", subtitlePickerKey)
        super.onSaveInstanceState(outState)
    }

    private fun resumeAfterSubtitlePicker() {
        if (!pickingSubtitle && resumeAfterSubtitlePicker && player != null) {
            resumeAfterSubtitlePicker = false
            if (player?.currentMediaItem?.mediaId == subtitlePickerKey) player?.play()
        }
    }

    private fun pickSubtitle() {
        val controller = player ?: return
        if (subtitleImporting || pickingSubtitle || controller.currentMediaItem == null) return
        subtitlePickerKey = controller.currentMediaItem?.mediaId.orEmpty()
        resumeAfterSubtitlePicker = controller.playWhenReady
        pickingSubtitle = true
        try { subtitlePicker.launch(arrayOf("*/*")) }
        catch (_: Exception) {
            pickingSubtitle = false
            resumeAfterSubtitlePicker = false
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_SHORT).show()
        }
    }

    private fun importSubtitle(uri: Uri, expectedKey: String) {
        lifecycleScope.launch {
            subtitleImporting = true
            try {
                val subtitle = SubtitleImporter.import(applicationContext, uri)
                if (player?.currentMediaItem?.mediaId != expectedKey) {
                    SubtitleImporter.file(applicationContext, subtitle.fileName)?.delete()
                    Toast.makeText(this@PlayerActivity, "当前视频已变化，请重新选择字幕", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                sendCommand(PlaybackService.COMMAND_ATTACH_SUBTITLE, Bundle().apply {
                    putString(PlaybackService.ARG_MEDIA_KEY, expectedKey)
                    putString(PlaybackService.ARG_SUBTITLE_FILE, subtitle.fileName)
                    putString(PlaybackService.ARG_SUBTITLE_MIME, subtitle.mimeType)
                    putString(PlaybackService.ARG_SUBTITLE_LABEL, subtitle.label)
                }) { code ->
                    if (code != SessionResult.RESULT_SUCCESS) SubtitleImporter.file(applicationContext, subtitle.fileName)?.delete()
                    Toast.makeText(this@PlayerActivity, if (code == SessionResult.RESULT_SUCCESS) "字幕已导入" else "字幕导入失败，请重试", Toast.LENGTH_SHORT).show()
                }
            } catch (cancelled: CancellationException) { throw cancelled }
              catch (error: Exception) {
                Toast.makeText(this@PlayerActivity, if (error is IllegalArgumentException) error.message ?: "字幕格式无法识别" else "无法读取字幕，请检查文件后重试", Toast.LENGTH_LONG).show()
            } finally { subtitleImporting = false }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (pickingSubtitle) return
        if (isFinishing || exitReason == PlaybackExitReason.RETURN) return
        exitReason = PlaybackExitReason.HOME
        val reason = PlaybackPolicy.resolveExitReason(exitReason, getSystemService(PowerManager::class.java).isInteractive)
        // This device uses explicit entry; system PiP gestures remain system-owned.
        val p = player ?: return
        if (PlaybackPolicy.onLeave(
                p.playWhenReady && p.playbackState != Player.STATE_ENDED,
                prefs.backgroundPlaybackOptions, reason, audioOnlyRequested, prefs.autoPipEnabled,
            ) == BackgroundAction.PICTURE_IN_PICTURE
        ) enterPipMode()
    }

    /** Parameters shared by manual entry and automatic entry on leaving for Home. */
    private fun pipEntryParams(playing: Boolean): PictureInPictureParams {
        val size = player?.videoSize
        val ratio = if (size != null && size.width > 0 && size.height > 0) {
            size.width.toFloat() / size.height.toFloat()
        } else {
            16f / 9f
        }
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(ratio.coerceIn(0.5f, 2.39f).times(1000).toInt(), 1000))
            .setActions(pipRemoteActions(this, playing))
            // This controls the transition style, not whether the system can resize PiP.
            .setSeamlessResizeEnabled(false)
            .build()
    }

    private fun updatePipActions() {
        if (!isInPictureInPictureMode) return
        val playing = player?.isPlaying == true
        if (lastPipActionsPlaying == playing) return
        // The system merges only explicitly supplied fields. Do not resubmit geometry.
        runCatching {
            setPictureInPictureParams(PictureInPictureParams.Builder()
                .setActions(pipRemoteActions(this, playing)).build())
        }.onSuccess { lastPipActionsPlaying = playing }
    }

    private fun enterPipMode() {
        if (isInPictureInPictureMode || pipEntryPending || isFinishing || isDestroyed) return
        val p = player ?: return
        val playing = p.isPlaying
        val params = pipEntryParams(playing)
        pipEntryPending = true
        lastPipActionsPlaying = playing
        val entered = runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)
        if (!entered) {
            pipEntryPending = false
            lastPipActionsPlaying = null
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipEntryPending = false
        pipMode = isInPictureInPictureMode
        if (isInPictureInPictureMode) updatePipActions() else {
            lastPipActionsPlaying = null
            updatePlayerStatusBar()
        }
    }

    private fun rotate() {
        requestedOrientation = if (resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
        ) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
    }

    override fun onStop() {
        super.onStop()
        activityVisible = false
        val reason = PlaybackPolicy.resolveExitReason(exitReason, getSystemService(PowerManager::class.java).isInteractive)
        sendVisibility(false, reason)
    }

    override fun onDestroy() {
        PipActions.clear()
        player?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        player = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_URI = "extra_uri"
        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_EXTERNAL = "extra_external"

        internal fun externalIntent(context: Context, uri: Uri, title: String): Intent =
            Intent(context, PlayerActivity::class.java)
                .setDataAndType(uri, "video/*")
                .apply { clipData = ClipData.newRawUri("video", uri) }
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .putExtra(EXTRA_URI, uri.toString())
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_EXTERNAL, true)

        fun start(context: Context, item: VideoItem) {
            if (PrefsStore(context).useSamsungVideoPlayer) {
                SamsungVideoPlayer.open(context, item.uri, item.mimeType)
                return
            }
            context.startActivity(
                Intent(context, PlayerActivity::class.java)
                    .putExtra(EXTRA_URI, item.uri.toString())
                    .putExtra(EXTRA_ID, item.id)
                    .putExtra(EXTRA_TITLE, item.name),
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun PlayerScreen(
    player: Player,
    initialSpeed: Float,
    longPressSpeedEnabled: Boolean,
    seekPreviewEnabled: Boolean,
    fineScrubbingEnabled: Boolean,
    onControlsVisibilityChanged: (Boolean) -> Unit,
    miniMode: Boolean = false,
    onSpeedChanged: (Float) -> Unit,
    onRotate: () -> Unit,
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
    var playing by remember(player) { mutableStateOf(player.isPlaying) }
    var pausedOrEnded by remember { mutableStateOf(!player.playWhenReady || player.playbackState == Player.STATE_ENDED) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var popupVisible by remember { mutableStateOf(false) }
    var detailsVisible by remember { mutableStateOf(false) }
    var timelineVisible by remember { mutableStateOf(false) }
    var tracksVisible by remember { mutableStateOf(false) }
    var subtitleDelayMs by remember { mutableStateOf(memory.subtitleDelay(currentKey)) }
    var subtitleDelayPending by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(initialSpeed) }
    var boosting by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableStateOf(memory.preference(currentKey).resizeMode) }
    var scrubbing by remember { mutableStateOf(false) }
    LaunchedEffect(preview, lifecycleOwner, miniMode, duration > 0) {
        val repository = preview ?: return@LaunchedEffect
        repository.setActive(false)
        if (miniMode) return@LaunchedEffect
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

    val showControls = !miniMode && (controlsVisible || pausedOrEnded) &&
        !detailsVisible && !timelineVisible && !tracksVisible
    LaunchedEffect(showControls) { onControlsVisibilityChanged(showControls) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                duration = player.duration.coerceAtLeast(0L)
                if (!scrubbing) position = player.currentPosition
                playing = player.isPlaying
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
        when {
            player.playbackState == Player.STATE_ENDED -> { player.seekTo(0L); player.play() }
            player.isPlaying -> player.pause()
            else -> player.play()
        }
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

        if (!miniMode) {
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
                .pointerInput(locked) {
                    if (locked) return@pointerInput
                    val activity = context as? Activity
                    var startedLeft = false
                    var totalDrag = 0f
                    var startBrightness = 0.5f
                    var startVolumeStep = 0
                    var maxStep = 15
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            startedLeft = offset.x < size.width / 2f
                            totalDrag = 0f
                            if (startedLeft) {
                                startBrightness = activity?.let { currentBrightness(it) } ?: 0.5f
                            } else {
                                startVolumeStep = currentVolumeStep(context)
                                maxStep = maxVolumeStep(context).coerceAtLeast(1)
                            }
                        },
                        onDragEnd = { },
                    ) { _, dragAmount ->
                        totalDrag += dragAmount
                        if (abs(totalDrag) < 24f) return@detectVerticalDragGestures
                        val fraction = (-totalDrag / (size.height * 0.6f)).coerceIn(-1f, 1f)
                        if (startedLeft) {
                            val target = (startBrightness + fraction).coerceIn(0.05f, 1f)
                            activity?.let { setBrightness(it, target) }
                            hint = "亮度 ${(target * 100).roundToInt()}%"
                        } else {
                            val target = (startVolumeStep + fraction * maxStep)
                                .roundToInt()
                                .coerceIn(0, maxStep)
                            setVolumeStep(context, target)
                            hint = "音量 ${target * 100 / maxStep}%"
                        }
                    }
                },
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

private fun currentBrightness(activity: Activity): Float {
    val attrs = activity.window.attributes
    return if (attrs.screenBrightness < 0f) 0.5f else attrs.screenBrightness
}

private fun setBrightness(activity: Activity, value: Float) {
    val window = activity.window
    val attrs = window.attributes
    attrs.screenBrightness = value.coerceIn(0.05f, 1f)
    window.attributes = attrs
}

private fun currentVolumeStep(context: Context): Int {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0
    return am.getStreamVolume(AudioManager.STREAM_MUSIC)
}

private fun maxVolumeStep(context: Context): Int {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 15
    return am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
}

private fun setVolumeStep(context: Context, step: Int) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    am.setStreamVolume(AudioManager.STREAM_MUSIC, step.coerceIn(0, max), AudioManager.FLAG_SHOW_UI)
}

internal fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
