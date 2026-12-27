package com.local.videolib.player

import android.app.PictureInPictureParams
import android.app.PictureInPictureUiState
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.local.videolib.MainActivity
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.VideoItem
import com.local.videolib.ui.theme.VideoLibTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val EXTRA_URI = "extra_uri"
private const val EXTRA_ID = "extra_id"
private const val EXTRA_TITLE = "extra_title"
private const val EXTRA_EXTERNAL = "extra_external"
private const val STATE_PLAYER = "player_request"

/** Only one screen draws in the activity. Preserve the library state across playback. */
@Composable
internal fun PlaybackPages(
    playing: Boolean,
    library: @Composable () -> Unit,
    player: @Composable () -> Unit,
) {
    val pages = rememberSaveableStateHolder()
    if (playing) player() else pages.SaveableStateProvider("library") { library() }
}

/** In-app playback shares the library window. The private activity hosts external playback. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
abstract class PlaybackHostActivity(private val hasLibrary: Boolean) : AppCompatActivity() {
    private var request by mutableStateOf<Intent?>(null)
    private var originalOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private var originalBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    private var subtitleJob: Job? = null

    @Composable
    protected open fun LibraryContent() = Unit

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

    private val pipEntry = PlayerPipEntry(this)
    private var lastPipActionsPlaying: Boolean? = null

    private val playbackWindow by lazy { PlaybackWindow(window) }
    private val startup = PlaybackStartupRecovery()

    private fun updateScreenTimeout() {
        val current = player ?: return playbackWindow.clear()
        playbackWindow.update(activityVisible && !audioOnlyRequested, current.isPlaying, current.playWhenReady,
            current.playbackState, current.playerError != null)
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (player !== this@PlaybackHostActivity.player) return
            startup.update(player)
            updateScreenTimeout()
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
        prefs = PrefsStore(applicationContext)
        val initial = if (hasLibrary) {
            enableEdgeToEdge()
            // The launcher is exported. Never treat its extras as a trusted video request.
            if (savedInstanceState == null) resumeRequest(intent)
            else savedInstanceState.getParcelable(STATE_PLAYER, Intent::class.java)
        } else {
            intent.takeIf { it.hasExtra(EXTRA_URI) || it.action == PlaybackService.ACTION_RESUME }
                ?: run { finish(); return }
        }
        if (initial != null) openPlayer(initial)

        setContent {
            VideoLibTheme {
                PlaybackPages(
                    playing = request != null,
                    library = { if (hasLibrary) LibraryContent() },
                    player = {
                        BackHandler(onBack = ::leavePlayer)
                        PlaybackContent()
                    },
                )
            }
        }
    }

    @Composable
    private fun PlaybackContent() {
        val controller = player
        if (controller == null || mediaKey.isEmpty()) {
            Box(Modifier.fillMaxSize().background(Color.Black))
        } else {
            key(mediaKey) {
                PlayerScreen(
                    player = controller,
                    retryPending = startup.retryPending,
                    initialSpeed = controller.playbackParameters.speed,
                    longPressSpeedEnabled = longPressSpeedEnabled,
                    seekPreviewEnabled = seekPreviewEnabled,
                    fineScrubbingEnabled = fineScrubbingEnabled,
                    onControlsVisibilityChanged = ::onPlayerControlsVisibilityChanged,
                    onSpeedChanged = { PlaybackMemoryStore(applicationContext).saveSpeed(mediaKey, it) },
                    onRotate = { rotate() },
                    onExit = ::leavePlayer,
                    miniMode = pipEntry.miniMode,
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
                            if (code != SessionResult.RESULT_SUCCESS) Toast.makeText(this@PlaybackHostActivity, "字幕延迟调整失败，请重试", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        }
    }

    private fun resumeRequest(source: Intent): Intent? =
        if (PlaybackReturn.isLibraryResume(this, source)) Intent(PlaybackService.ACTION_RESUME) else null

    internal fun openPlayer(next: Intent) {
        if (isFinishing || isDestroyed) return
        val opening = request == null
        startup.cancel()
        request = next
        pendingOpen = next.takeIf { it.hasExtra(EXTRA_URI) }
        // Wait for the new item before attaching a TextureView or displaying an old error.
        if (pendingOpen != null) mediaKey = ""
        if (!opening) {
            if (activityVisible) openPendingOrResume()
            return
        }
        pipEntry.onModeChanged(isInPictureInPictureMode)
        originalOrientation = requestedOrientation
        originalBrightness = window.attributes.screenBrightness
        exitReason = PlaybackExitReason.HOME
        refreshPlaybackPreferences()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        updatePlayerStatusBar()

        // Media3 stays in the service while this window switches between the library and playback.
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (!isDestroyed && !isFinishing && controllerFuture === future) {
                runCatching { future.get() }.onSuccess { controller ->
                    player = controller
                    if (pendingOpen == null) mediaKey = controller.currentMediaItem?.mediaId.orEmpty()
                    controller.addListener(playerListener)
                    if (isInPictureInPictureMode) PipActions.bind(controller)
                    updateScreenTimeout()
                    if (activityVisible) openPendingOrResume()
                    if (activityVisible) resumeAfterSubtitlePicker()
                }.onFailure {
                    Toast.makeText(this, "无法连接播放器，请重新打开视频", Toast.LENGTH_LONG).show()
                    leavePlayer()
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun onPlayerControlsVisibilityChanged(visible: Boolean) {
        if (request == null || playerControlsVisible == visible) return
        playerControlsVisible = visible
        updatePlayerStatusBar()
    }

    private fun updatePlayerStatusBar() {
        if (request == null || isFinishing || isDestroyed || isInPictureInPictureMode) return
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
        if (request == null && hasLibrary) enableEdgeToEdge()
        else if (activityVisible) updatePlayerStatusBar()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (hasLibrary) {
            resumeRequest(intent)?.let { if (request == null) openPlayer(it) }
            return
        }
        setIntent(intent)
        openPlayer(intent)
    }

    private fun openPendingOrResume() {
        val controller = player ?: return
        audioOnlyRequested = false
        updateScreenTimeout()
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
                    leavePlayer(); return
                }
            }
            val uri = request.getStringExtra(EXTRA_URI).orEmpty()
            val target = if (external) ExternalVideoPolicy.mediaKey(uri) else uri
            if (!external) startup.begin(target)
            sendCommand(PlaybackService.COMMAND_OPEN, Bundle().apply {
                putString(PlaybackService.ARG_URI, uri)
                putLong(PlaybackService.ARG_ID, id)
                putBoolean(PlaybackService.ARG_EXTERNAL, external)
                putBoolean(PlaybackService.ARG_LIBRARY_WINDOW, hasLibrary)
                putString(PlaybackService.ARG_TITLE, request.getStringExtra(EXTRA_TITLE))
            }) { result ->
                if (serial != openRequestSerial) return@sendCommand
                if (result != SessionResult.RESULT_SUCCESS) {
                    Toast.makeText(this, "无法打开视频，请检查文件及读取权限", Toast.LENGTH_LONG).show()
                    leavePlayer()
                } else if (controller.currentMediaItem?.mediaId == target) {
                    // Reopening the same item does not produce an item transition.
                    mediaKey = target
                }
            }
        } else {
            sendVisibility(true) {
                if (player?.currentMediaItem == null) leavePlayer()
            }
        }
    }

    private fun sendCommand(action: String, args: Bundle = Bundle.EMPTY, onResult: (Int) -> Unit = {}) {
        val controller = player ?: return
        val future = controller.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        future.addListener({
            if (!isDestroyed && player === controller) {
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

    internal fun leavePlayer() {
        if (request == null) return
        startup.cancel()
        exitReason = PlaybackExitReason.RETURN
        if (!hasLibrary) {
            finish()
            return
        }
        if (activityVisible) sendVisibility(false, exitReason)
        // 返回列表会先断开控制器，等到 PlayerView 销毁时再解绑已经无法通知播放服务。
        val controller = player
        if (mediaKey.isNotEmpty() && controller?.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE) == true) {
            controller.clearVideoSurface()
        }
        disconnectPlayer()
        requestedOrientation = originalOrientation
        window.attributes = window.attributes.apply { screenBrightness = originalBrightness }
        enableEdgeToEdge()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            show(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun enterAudioMode() {
        startup.cancel()
        audioOnlyRequested = true
        updateScreenTimeout()
        sendCommand(PlaybackService.COMMAND_AUDIO) { result ->
            if (result == SessionResult.RESULT_SUCCESS) {
                if (activityVisible) moveTaskToBack(true)
            } else {
                audioOnlyRequested = false
                updateScreenTimeout()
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
        if (request == null) return
        if (!isInPictureInPictureMode) pipEntry.onModeChanged(false)
        updatePlayerStatusBar()
        refreshPlaybackPreferences()
        resumeAfterSubtitlePicker()
    }

    private fun refreshPlaybackPreferences() {
        longPressSpeedEnabled = prefs.longPressSpeedEnabled
        seekPreviewEnabled = prefs.seekPreviewEnabled
        fineScrubbingEnabled = prefs.fineScrubbingEnabled
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (hasLibrary) request?.let { outState.putParcelable(STATE_PLAYER, it) }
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
        subtitleJob = lifecycleScope.launch {
            subtitleImporting = true
            try {
                val subtitle = SubtitleImporter.import(applicationContext, uri)
                if (player?.currentMediaItem?.mediaId != expectedKey) {
                    SubtitleImporter.file(applicationContext, subtitle.fileName)?.delete()
                    Toast.makeText(this@PlaybackHostActivity, "当前视频已变化，请重新选择字幕", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                sendCommand(PlaybackService.COMMAND_ATTACH_SUBTITLE, Bundle().apply {
                    putString(PlaybackService.ARG_MEDIA_KEY, expectedKey)
                    putString(PlaybackService.ARG_SUBTITLE_FILE, subtitle.fileName)
                    putString(PlaybackService.ARG_SUBTITLE_MIME, subtitle.mimeType)
                    putString(PlaybackService.ARG_SUBTITLE_LABEL, subtitle.label)
                }) { code ->
                    if (code != SessionResult.RESULT_SUCCESS) SubtitleImporter.file(applicationContext, subtitle.fileName)?.delete()
                    Toast.makeText(this@PlaybackHostActivity, if (code == SessionResult.RESULT_SUCCESS) "字幕已导入" else "字幕导入失败，请重试", Toast.LENGTH_SHORT).show()
                }
            } catch (cancelled: CancellationException) { throw cancelled }
              catch (error: Exception) {
                Toast.makeText(this@PlaybackHostActivity, if (error is IllegalArgumentException) error.message ?: "字幕格式无法识别" else "无法读取字幕，请检查文件后重试", Toast.LENGTH_LONG).show()
            } finally { subtitleImporting = false }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (request == null || pickingSubtitle) return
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
        if (pipEntry.miniMode || isInPictureInPictureMode || isFinishing || isDestroyed) return
        val p = player ?: return
        val playing = p.isPlaying
        val params = pipEntryParams(playing)
        lastPipActionsPlaying = playing
        if (pipEntry.enter(params)) PipActions.bind(p)
        else lastPipActionsPlaying = null
    }

    override fun onPictureInPictureUiStateChanged(pipState: PictureInPictureUiState) {
        super.onPictureInPictureUiStateChanged(pipState)
        if (request != null && pipState.isTransitioningToPip) pipEntry.onModeChanged(true)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (request == null) return
        pipEntry.onModeChanged(isInPictureInPictureMode)
        if (isInPictureInPictureMode) {
            player?.let(PipActions::bind)
            updatePipActions()
        } else {
            PipActions.unbind(player)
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

    override fun onPause() {
        startup.cancel()
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        activityVisible = false
        startup.cancel()
        if (request == null) return
        playbackWindow.clear()
        val reason = PlaybackPolicy.resolveExitReason(exitReason, getSystemService(PowerManager::class.java).isInteractive)
        sendVisibility(false, reason)
    }

    private fun disconnectPlayer() {
        if (request == null) return
        startup.cancel()
        request = null
        pendingOpen = null
        openRequestSerial++
        subtitleJob?.cancel()
        subtitleJob = null
        subtitleImporting = false
        pickingSubtitle = false
        resumeAfterSubtitlePicker = false
        subtitlePickerKey = ""
        pipEntry.onModeChanged(false)
        lastPipActionsPlaying = null
        playerControlsVisible = false
        audioOnlyRequested = false
        mediaKey = ""
        playbackWindow.clear()
        PipActions.unbind(player)
        player?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        player = null
    }

    override fun onDestroy() {
        disconnectPlayer()
        super.onDestroy()
    }
}

class PlayerActivity : PlaybackHostActivity(hasLibrary = false) {
    companion object {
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
            val request = Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_URI, item.uri.toString())
                .putExtra(EXTRA_ID, item.id)
                .putExtra(EXTRA_TITLE, item.name)
            if (context is MainActivity) context.openPlayer(request)
            else context.startActivity(request)
        }
    }
}
