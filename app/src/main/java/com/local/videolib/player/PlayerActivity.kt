package com.local.videolib.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.util.Rational
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Bundle
import android.os.PowerManager
import android.widget.Toast
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.local.videolib.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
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
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.VideoItem
import com.local.videolib.ui.components.LibraryDropdownMenu
import com.local.videolib.ui.components.LibraryDropdownMenuItem
import com.local.videolib.ui.theme.VideoLibTheme
import kotlinx.coroutines.delay
import com.google.common.util.concurrent.ListenableFuture
import kotlin.math.abs
import kotlin.math.roundToInt

private val PlayerControlBackground = Color.White.copy(alpha = 0.14f)
private val PlayerControlBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private var player by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private lateinit var prefs: PrefsStore
    private var pendingOpen: Intent? = null
    private var activityVisible = false
    private var audioOnlyRequested = false
    private var exitReason = PlaybackExitReason.HOME
    private var mediaKey by mutableStateOf("")
    private var initialResumeMs by mutableLongStateOf(0L)
    private var pipEnabled by mutableStateOf(false)
    private var longPressSpeedEnabled by mutableStateOf(true)

    private var pipMode by mutableStateOf(false)

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            runCatching { setPictureInPictureParams(pipParams()) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaKey = mediaItem?.mediaId.orEmpty()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getStringExtra(EXTRA_URI) == null && intent.action != PlaybackService.ACTION_RESUME) {
            finish()
            return
        }
        prefs = PrefsStore(applicationContext)
        pendingOpen = intent.takeIf { it.hasExtra(EXTRA_URI) }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leavePlayer()
        })

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            show(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        PipActions.onRewind = {
            player?.seekBack()
            runCatching { setPictureInPictureParams(pipParams()) }
        }
        PipActions.onForward = {
            player?.seekForward()
            runCatching { setPictureInPictureParams(pipParams()) }
        }
        PipActions.onTogglePlay = {
            player?.let { if (it.isPlaying) it.pause() else it.play() }
            runCatching { setPictureInPictureParams(pipParams()) }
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
                            resumeMs = initialResumeMs,
                            longPressSpeedEnabled = longPressSpeedEnabled,
                            onSpeedChanged = { prefs.lastSpeed = it },
                            onBack = { leavePlayer() },
                            onRotate = { rotate() },
                            miniMode = pipMode,
                            pipEnabled = pipEnabled,
                            onEnterPip = { enterPipMode() },
                            onAudioOnly = { enterAudioMode() },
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
                }.onFailure {
                    Toast.makeText(this, "无法连接播放器，请重新打开视频", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }, ContextCompat.getMainExecutor(this))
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
            val id = request.getLongExtra(EXTRA_ID, -1L)
            initialResumeMs = if (controller.currentMediaItem?.mediaId == id.toString()) 0L else prefs.resumePosition(id)
            sendCommand(PlaybackService.COMMAND_OPEN, Bundle().apply {
                putString(PlaybackService.ARG_URI, request.getStringExtra(EXTRA_URI))
                putLong(PlaybackService.ARG_ID, id)
                putString(PlaybackService.ARG_TITLE, request.getStringExtra(EXTRA_TITLE))
            }) { result ->
                if (result != SessionResult.RESULT_SUCCESS) finish()
            }
        } else {
            initialResumeMs = 0L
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
        pipEnabled = prefs.pipEnabled
        longPressSpeedEnabled = prefs.longPressSpeedEnabled
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isFinishing || exitReason == PlaybackExitReason.RETURN) return
        exitReason = PlaybackExitReason.HOME
        val reason = PlaybackPolicy.resolveExitReason(exitReason, getSystemService(PowerManager::class.java).isInteractive)
        // 这台机型上 autoEnter 不生效，改为显式进入；seamlessResize=false 让过渡更干脆
        val p = player ?: return
        if (PlaybackPolicy.onLeave(
                p.playWhenReady && p.playbackState != Player.STATE_ENDED,
                prefs.backgroundPlaybackOptions, reason, audioOnlyRequested, prefs.pipEnabled,
            ) == BackgroundAction.PICTURE_IN_PICTURE
        ) enterPipMode()
    }

    /** 小窗参数：autoEnter 让系统接管返回桌面的过渡，避免多一次启动动画 */
    private fun pipParams(): PictureInPictureParams {
        val size = player?.videoSize
        val ratio = if (size != null && size.height > 0) {
            size.width.toFloat() / size.height.toFloat()
        } else {
            16f / 9f
        }
        val playing = player?.isPlaying == true
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(ratio.coerceIn(0.5f, 2.4f).times(1000).toInt(), 1000))
            .setActions(pipRemoteActions(this, playing))
            // 关闭“无缝缩放”：小窗直接以最终尺寸出现，不再播放放大/缩小过渡动画
            .setSeamlessResizeEnabled(false)
            .build()
    }

    private fun enterPipMode() {
        val p = player ?: return
        val size = p.videoSize
        val ratio = if (size.height > 0) {
            size.width.toFloat() / size.height.toFloat()
        } else {
            16f / 9f
        }
        val params = pipParams()
        runCatching {
            setPictureInPictureParams(params)
            enterPictureInPictureMode(params)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode = isInPictureInPictureMode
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

        fun start(context: Context, item: VideoItem) {
            context.startActivity(
                Intent(context, PlayerActivity::class.java)
                    .putExtra(EXTRA_URI, item.uri.toString())
                    .putExtra(EXTRA_ID, item.id)
                    .putExtra(EXTRA_TITLE, item.name),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun PlayerScreen(
    player: Player,
    initialSpeed: Float,
    resumeMs: Long,
    longPressSpeedEnabled: Boolean,
    miniMode: Boolean = false,
    onSpeedChanged: (Float) -> Unit,
    onBack: () -> Unit,
    onRotate: () -> Unit,
    pipEnabled: Boolean = false,
    onEnterPip: () -> Unit = {},
    onAudioOnly: () -> Unit = {},
) {
    val context = LocalContext.current

    var duration by remember { mutableLongStateOf(0L) }
    var position by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(true) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(initialSpeed) }
    var boosting by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var hint by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(player) {
        if (resumeMs > 3_000L) hint = "从 ${formatTime(resumeMs)} 继续播放"
    }

    LaunchedEffect(player) {
        while (true) {
            duration = player.duration.coerceAtLeast(0L)
            if (!scrubbing) position = player.currentPosition
            playing = player.isPlaying
            delay(250)
        }
    }

    LaunchedEffect(miniMode) {
        if (miniMode) {
            controlsVisible = false
            locked = false
        }
    }

    LaunchedEffect(controlsVisible, playing, scrubbing) {
        if (controlsVisible && playing && !scrubbing && !locked) {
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
        controlsVisible = true
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun seekToFraction(fraction: Float) {
        if (duration <= 0) return
        val target = (fraction.toDouble() * duration).toLong().coerceIn(0L, duration)
        player.seekTo(target)
        position = target
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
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
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(bottom = 8.dp)
                .pointerInput(locked, duration) {
                    detectTapGestures(
                        onTap = { toggleControls() },
                        onDoubleTap = { offset ->
                            if (!locked) {
                                if (offset.x < size.width / 2f) seekBy(-10_000) else seekBy(10_000)
                            }
                        },
                    )
                }
                .pointerInput(longPressSpeedEnabled, locked, speed) {
                    if (!longPressSpeedEnabled || locked) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val upBeforeTimeout = withTimeoutOrNull(
                            viewConfiguration.longPressTimeoutMillis,
                        ) {
                            waitForUpOrCancellation()
                        }
                        if (upBeforeTimeout == null) {
                            boosting = true
                            player.setPlaybackSpeed(2f)
                            waitForUpOrCancellation()
                            boosting = false
                            player.setPlaybackSpeed(speed)
                        }
                    }
                }
                .pointerInput(locked, duration) {
                    if (locked) return@pointerInput
                    var baseFraction = 0f
                    var dragTotal = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            if (duration > 0) {
                                baseFraction = player.currentPosition.toFloat() / duration
                                dragTotal = 0f
                                scrubFraction = baseFraction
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
                            scrubFraction =
                                (baseFraction + dragTotal / size.width * 1.2f).coerceIn(0f, 1f)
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

        if (scrubbing && duration > 0 && !controlsVisible) {
            val target = (scrubFraction.toDouble() * duration).toLong()
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 72.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "${formatTime(target)} / ${formatTime(duration)}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        hint?.let { text ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(text = text, color = Color.White, fontSize = 14.sp)
            }
        }

        if (boosting) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 56.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "2x",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        AnimatedVisibility(
            visible = controlsVisible || !playing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f))) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = formatTime(position),
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    if (!locked) {
                        IconButton(onClick = onAudioOnly) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_headphones),
                                contentDescription = "音频播放",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (!locked && pipEnabled) {
                        IconButton(onClick = onEnterPip) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_pip),
                                contentDescription = "小窗播放",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (!locked) {
                        Box {
                            IconButton(onClick = { moreMenu = true }) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "更多",
                                    tint = Color.White,
                                )
                            }
                            LibraryDropdownMenu(
                                expanded = moreMenu,
                                onDismissRequest = { moreMenu = false },
                                offset = DpOffset((-4).dp, (-2).dp),
                                containerColor = PlayerControlBackground,
                                border = PlayerControlBorder,
                                shadowElevation = 0.dp,
                            ) {
                                listOf(
                                    "适应屏幕" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
                                    "拉伸填满" to AspectRatioFrameLayout.RESIZE_MODE_FILL,
                                    "裁剪填满" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                                ).forEach { (label, mode) ->
                                    LibraryDropdownMenuItem(
                                        text = label,
                                        selected = mode == resizeMode,
                                        contentColor = Color.White.copy(alpha = if (mode == resizeMode) 1f else 0.7f),
                                        onClick = {
                                            resizeMode = mode
                                            moreMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                ) {
                    IconButton(onClick = { seekBy(-10_000) }, enabled = !locked) {
                        Icon(
                            Icons.Default.Replay10,
                            contentDescription = "快退 10 秒",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    val ended = player.playbackState == Player.STATE_ENDED
                    IconButton(
                        onClick = {
                            when {
                                ended -> {
                                    player.seekTo(0L)
                                    player.play()
                                }
                                player.isPlaying -> player.pause()
                                else -> player.play()
                            }
                            controlsVisible = true
                        },
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color.White.copy(alpha = 0.12f), CircleShape),
                    ) {
                        if (ended) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_reset),
                                contentDescription = "重新播放",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (playing) "暂停" else "播放",
                                tint = Color.White,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                    IconButton(onClick = { seekBy(10_000) }, enabled = !locked) {
                        Icon(
                            Icons.Default.Forward10,
                            contentDescription = "快进 10 秒",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(PlayerControlBackground)
                        .border(
                            border = PlayerControlBorder,
                            shape = RoundedCornerShape(20.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (locked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            IconButton(onClick = { locked = false }) {
                                Icon(
                                    Icons.Default.LockOpen,
                                    contentDescription = "解锁",
                                    tint = Color.White,
                                )
                            }
                        }
                        return@Column
                    }

                    val shownFraction = if (duration > 0) {
                        if (scrubbing) scrubFraction else (position.toFloat() / duration)
                    } else {
                        0f
                    }
                    val shownPosition = if (scrubbing && duration > 0) {
                        (scrubFraction.toDouble() * duration).toLong()
                    } else {
                        position
                    }

                    Slider(
                        value = shownFraction.coerceIn(0f, 1f),
                        onValueChange = { value ->
                            scrubbing = true
                            scrubFraction = value
                            controlsVisible = true
                        },
                        onValueChangeFinished = {
                            seekToFraction(scrubFraction)
                            scrubbing = false
                        },
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .background(Color.White, CircleShape),
                            )
                        },
                        track = { sliderState ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.28f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(sliderState.coercedValueAsFraction)
                                        .height(4.dp)
                                        .background(Color.White),
                                )
                            }
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        ),
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = formatTime(shownPosition),
                            color = Color.White,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = " / ${formatTime(duration)}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Box {
                            TextButton(onClick = { speedMenu = true }) {
                                Text(
                                    text = formatSpeed(if (boosting) 2f else speed),
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            LibraryDropdownMenu(
                                expanded = speedMenu,
                                onDismissRequest = { speedMenu = false },
                                containerColor = PlayerControlBackground,
                                border = PlayerControlBorder,
                                shadowElevation = 0.dp,
                            ) {
                                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                                    LibraryDropdownMenuItem(
                                        text = formatSpeed(value),
                                        selected = value == speed,
                                        contentColor = Color.White.copy(alpha = if (value == speed) 1f else 0.7f),
                                        onClick = {
                                            applySpeed(value)
                                            speedMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onRotate) {
                            Icon(
                                Icons.Default.ScreenRotation,
                                contentDescription = "旋转",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = { locked = true }) {
                            Icon(Icons.Default.Lock, contentDescription = "锁定", tint = Color.White)
                        }
                    }
                }
            }
        }
        }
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

private fun formatSpeed(value: Float): String {
    val rounded = (value * 100).roundToInt() / 100f
    return if (rounded % 1f == 0f) "${rounded.toInt()}x" else "${rounded}x"
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
