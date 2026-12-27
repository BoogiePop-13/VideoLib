package com.local.videolib.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Size
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Format
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.local.videolib.data.LIBRARY_URI_PREFIX
import com.local.videolib.data.PrefsStore
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Single player owner, including when the video Activity is stopped or destroyed.
 * https://developer.android.com/media/media3/session/background-playback
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var prefs: PrefsStore
    private val progressCheckpoint = PlaybackProgressCheckpoint(
        save = { id, position -> prefs.saveResumePosition(id, position) },
        clear = { id -> prefs.clearResumePosition(id) },
    )
    private lateinit var sharedPrefs: SharedPreferences
    private val subtitleTiming = SubtitleTiming()
    private var pendingExternalSubtitleId: String? = null
    private var pendingAudioFormat: Format? = null
    private val handler = Handler(Looper.getMainLooper())
    private var visible = false
    private var audioOnly = false
    private var hiddenReason = PlaybackExitReason.HOME
    private var screenOff = false
    private val artworkScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val artwork = PlaybackArtwork(artworkScope, ::readArtwork, ::publishArtwork)

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOff = true
                    hiddenReason = PlaybackExitReason.SCREEN_OFF
                }
                Intent.ACTION_SCREEN_ON -> screenOff = false
                else -> return
            }
            applyVisibility()
        }
    }

    private val progressSaver = object : Runnable {
        override fun run() {
            if (!player.isPlaying) return
            persistPosition()
            handler.postDelayed(this, 5_000L)
        }
    }
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in BACKGROUND_KEYS && (!visible || screenOff)) applyVisibility()
    }

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsStore(this)
        sharedPrefs = getSharedPreferences("video_prefs", MODE_PRIVATE)
        sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceListener)
        val renderers = SubtitleRenderersFactory(this, subtitleTiming).setEnableDecoderFallback(true)
        player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                handler.removeCallbacks(progressSaver)
                if (isPlaying) handler.postDelayed(progressSaver, 5_000L) else persistPosition()
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                persistPosition()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updateSubtitleDuration()
                if (playbackState == Player.STATE_READY) artwork.onPlaybackReady()
                if (playbackState == Player.STATE_ENDED) persistPosition()
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) { updateSubtitleDuration() }

            override fun onTracksChanged(tracks: Tracks) {
                val desiredId = pendingExternalSubtitleId ?: return
                val key = player.currentMediaItem?.mediaId.orEmpty()
                val parameters = importedSubtitleSelection(player.trackSelectionParameters, tracks, desiredId,
                    pendingAudioFormat, PlaybackMemoryStore(this@PlaybackService).subtitlesDisabled(key)) ?: return
                pendingExternalSubtitleId = null
                pendingAudioFormat = null
                player.trackSelectionParameters = parameters
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady) persistPosition()
            }
        })
        session = MediaSession.Builder(this, player)
            .setSessionActivity(resumeIntent(libraryWindow = false))
            .setMediaButtonPreferences(PlaybackNotification.buttons())
            .setCallback(SessionCallback())
            .build()
        ContextCompat.registerReceiver(this, screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HOLD_URI) return START_NOT_STICKY
        return super.onStartCommand(intent, flags, startId)
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.ConnectionResult> {
            if (controller.packageName != packageName && !controller.isTrusted && !session.isMediaNotificationController(controller)) {
                return Futures.immediateFuture(MediaSession.ConnectionResult.reject())
            }
            val result = MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailablePlayerCommands(PlaybackNotification.commands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS))
            if (controller.packageName == packageName) {
                result.setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(SessionCommand(COMMAND_OPEN, Bundle.EMPTY))
                        .add(SessionCommand(COMMAND_VISIBILITY, Bundle.EMPTY))
                        .add(SessionCommand(COMMAND_AUDIO, Bundle.EMPTY))
                        .add(SessionCommand(COMMAND_ATTACH_SUBTITLE, Bundle.EMPTY))
                        .add(SessionCommand(COMMAND_SUBTITLE_DELAY, Bundle.EMPTY))
                        .build(),
                )
            }
            return Futures.immediateFuture(result.build())
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (controller.packageName != packageName) {
                return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
            }
            val result = when (customCommand.customAction) {
                COMMAND_OPEN -> openVideo(args)
                COMMAND_VISIBILITY -> updateVisibility(args)
                COMMAND_AUDIO -> enterAudioMode()
                COMMAND_ATTACH_SUBTITLE -> attachSubtitle(args)
                COMMAND_SUBTITLE_DELAY -> setSubtitleDelay(args)
                else -> SessionError.ERROR_NOT_SUPPORTED
            }
            return Futures.immediateFuture(SessionResult(result))
        }
    }

    private fun updateVisibility(args: Bundle): Int {
        val reason = PlaybackExitReason.entries.firstOrNull { it.name == args.getString(ARG_EXIT_REASON) }
            ?: return SessionError.ERROR_BAD_VALUE
        visible = args.getBoolean(ARG_VISIBLE)
        val interactive = getSystemService(PowerManager::class.java).isInteractive
        if (visible) {
            audioOnly = false
            screenOff = !interactive
        }
        hiddenReason = PlaybackPolicy.resolveExitReason(reason, interactive && !screenOff)
        applyVisibility()
        return SessionResult.RESULT_SUCCESS
    }

    private fun resumeIntent(libraryWindow: Boolean): PendingIntent {
        val intent = PlaybackReturn.intent(this, libraryWindow)
        return PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openVideo(args: Bundle): Int {
        val uri = args.getString(ARG_URI)?.let(Uri::parse)
            ?: return SessionError.ERROR_BAD_VALUE
        val external = args.getBoolean(ARG_EXTERNAL, false)
        if (uri.scheme != "content" || uri.authority.isNullOrBlank()) return SessionError.ERROR_BAD_VALUE
        if (!external && uri.authority != "media") return SessionError.ERROR_BAD_VALUE
        val id = args.getLong(ARG_ID, -1L)
        if (!external && id < 0) return SessionError.ERROR_BAD_VALUE
        session?.setSessionActivity(resumeIntent(args.getBoolean(ARG_LIBRARY_WINDOW) && !external))
        val key = if (external) ExternalVideoPolicy.mediaKey(uri.toString()) else uri.toString()
        persistPosition()
        visible = true
        audioOnly = false
        screenOff = !getSystemService(PowerManager::class.java).isInteractive
        hiddenReason = PlaybackPolicy.resolveExitReason(PlaybackExitReason.HOME, !screenOff)
        val current = player.currentMediaItem
        if (current?.mediaId != key || current.localConfiguration?.uri != uri || player.mediaItemCount != 1) {
            val memory = PlaybackMemoryStore(this)
            val savedSubtitle = memory.attachedSubtitle(key)?.let(::subtitleConfiguration)
            subtitleTiming.delayMs = memory.subtitleDelay(key)
            subtitleTiming.durationUs = 0
            pendingExternalSubtitleId = savedSubtitle?.id?.takeUnless { memory.subtitlesDisabled(key) }
            pendingAudioFormat = null
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO).clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, memory.subtitlesDisabled(key))
                .setSelectTextByDefault(savedSubtitle != null).build()
            val item = MediaItem.Builder()
                .setMediaId(key)
                .setUri(uri)
                .setSubtitleConfigurations(listOfNotNull(savedSubtitle))
                .setMediaMetadata(MediaMetadata.Builder().setTitle(args.getString(ARG_TITLE, "视频库"))
                    .setExtras(Bundle().apply { putString(ARG_URI, uri.toString()) }).build())
                .build()
            val resume = if (external) 0L else prefs.resumePosition(key).takeIf { it > 3_000L } ?: 0L
            player.setMediaItem(item, resume)
            player.setPlaybackSpeed(PlaybackMemoryStore(this).preference(key).speed)
        }
        // Re-enable video only after replacing a background or audio-only item.
        applyVisibility()
        player.resumeVideo()
        if (player.currentMediaItem?.mediaMetadata?.artworkData == null) {
            artwork.load(uri.toString(), ready = player.playbackState == Player.STATE_READY)
        }
        return SessionResult.RESULT_SUCCESS
    }

    private fun updateSubtitleDuration() {
        subtitleTiming.durationUs = player.duration.takeIf { it in 1..Long.MAX_VALUE / 1000 }?.times(1000) ?: 0
    }

    private fun subtitleConfiguration(subtitle: AttachedSubtitle): MediaItem.SubtitleConfiguration? {
        val file = SubtitleImporter.file(this, subtitle.fileName) ?: return null
        val expectedMime = when (file.extension) { "srt" -> "application/x-subrip"; "vtt" -> "text/vtt"; "ass" -> "text/x-ssa"; else -> return null }
        if (expectedMime != subtitle.mimeType) return null
        return MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(file)).setId("$EXTERNAL_SUBTITLE_ID:${subtitle.fileName}")
            .setMimeType(subtitle.mimeType).setLabel(subtitle.label.ifBlank { "外挂字幕" }).setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
    }

    private fun attachSubtitle(args: Bundle): Int {
        val current = player.currentMediaItem ?: return SessionError.ERROR_INVALID_STATE
        if (args.getString(ARG_MEDIA_KEY) != current.mediaId) return SessionError.ERROR_INVALID_STATE
        val subtitle = AttachedSubtitle(args.getString(ARG_SUBTITLE_FILE).orEmpty(), args.getString(ARG_SUBTITLE_MIME).orEmpty(), args.getString(ARG_SUBTITLE_LABEL).orEmpty().take(128))
        val configuration = subtitleConfiguration(subtitle) ?: return SessionError.ERROR_BAD_VALUE
        val memory = PlaybackMemoryStore(this)
        val old = memory.attachedSubtitle(current.mediaId)
        try { memory.saveAttachedSubtitle(current.mediaId, subtitle) }
        catch (_: Exception) { return SessionError.ERROR_IO }
        memory.saveSubtitlesDisabled(current.mediaId, false)
        pendingAudioFormat = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.firstNotNullOfOrNull { group ->
            (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let(group::getTrackFormat)
        }
        pendingExternalSubtitleId = configuration.id
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO).clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).setSelectTextByDefault(true).build()
        val playing = player.playWhenReady
        val position = player.currentPosition
        player.setMediaItem(current.buildUpon().setSubtitleConfigurations(listOf(configuration)).build(), position)
        player.prepare()
        player.playWhenReady = playing
        if (old != null && old.fileName != subtitle.fileName) SubtitleImporter.file(this, old.fileName)?.delete()
        return SessionResult.RESULT_SUCCESS
    }

    private fun setSubtitleDelay(args: Bundle): Int {
        val current = player.currentMediaItem ?: return SessionError.ERROR_INVALID_STATE
        if (args.getString(ARG_MEDIA_KEY) != current.mediaId || !player.isCurrentMediaItemSeekable) return SessionError.ERROR_INVALID_STATE
        val delay = clampSubtitleDelay(args.getInt(ARG_SUBTITLE_DELAY))
        if (delay == subtitleTiming.delayMs) return SessionResult.RESULT_SUCCESS
        subtitleTiming.delayMs = delay
        PlaybackMemoryStore(this).saveSubtitleDelay(current.mediaId, delay)
        // Force a text-stream reset so discarded old cues are available when the delay moves backwards.
        // A 1ms seek avoids ExoPlayer's exact-same-position seek optimisation.
        player.seekTo((player.currentPosition + 1).coerceAtMost((player.duration - 1).coerceAtLeast(0)))
        return SessionResult.RESULT_SUCCESS
    }

    private suspend fun readArtwork(key: String): ByteArray? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(key)
        val bitmap = try {
            contentResolver.loadThumbnail(uri, Size(500, 500), null)
        } catch (_: Exception) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(this@PlaybackService, uri)
                retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 500, 500)
            } finally {
                retriever.release()
            }
        } ?: return@withContext null
        currentCoroutineContext().ensureActive()
        val samsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)
        val cover = if (samsung) {
            val software = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
            if (software == null) return@withContext null
            try {
                val pixels = IntArray(software.width * software.height)
                // getPixels returns sRGB values; the new opaque bitmap carries no HDR gainmap.
                software.getPixels(pixels, 0, software.width, 0, 0, software.width, software.height)
                Bitmap.createBitmap(notificationCoverPixels(pixels), software.width, software.height, Bitmap.Config.ARGB_8888)
            } finally {
                if (software !== bitmap) software.recycle()
            }
        } else bitmap
        try {
            ByteArrayOutputStream().use { output ->
                val format = if (samsung) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                if (cover.compress(format, 85, output)) output.toByteArray() else null
            }
        } finally {
            if (cover !== bitmap) cover.recycle()
        }
    }

    private fun publishArtwork(key: String, data: ByteArray) {
        val current = player.currentMediaItem ?: return
        if (current.localConfiguration?.uri.toString() != key) return
        // Metadata-only replacement preserves playback and feeds both SystemUI and the notification.
        // https://developer.android.com/media/media3/exoplayer/playlists#modifying_media_items
        val updated = current.buildUpon().setMediaMetadata(
            current.mediaMetadata.buildUpon()
                .setArtworkData(data, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                .build(),
        ).build()
        player.replaceMediaItem(player.currentMediaItemIndex, updated)
    }

    private fun enterAudioMode(): Int {
        if (player.currentMediaItem == null) return SessionError.ERROR_INVALID_STATE
        if (player.currentTracks.groups.isNotEmpty() && !player.currentTracks.isTypeSupported(C.TRACK_TYPE_AUDIO)) {
            return SessionError.ERROR_NOT_SUPPORTED
        }
        audioOnly = true
        applyVisibility()
        player.resumeVideo()
        return SessionResult.RESULT_SUCCESS
    }

    private fun applyVisibility() {
        val videoVisible = visible && !screenOff
        // Disable video decoding for audio/background playback; re-enable on return.
        // https://developer.android.com/media/media3/exoplayer/track-selection#disabling_track_types_or_groups
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !PlaybackPolicy.videoEnabled(videoVisible, audioOnly))
            .build()
        if (!videoVisible && !PlaybackPolicy.mayContinueHidden(prefs.backgroundPlaybackOptions, hiddenReason, audioOnly)) {
            player.pause()
            // 返回列表时释放旧解码器，保留媒体项与位置。重开由 resumeVideo 重新准备，播完仍从头播放。
            if (hiddenReason == PlaybackExitReason.RETURN &&
                player.currentMediaItem?.mediaId?.startsWith(LIBRARY_URI_PREFIX) == true &&
                (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)) {
                player.stop()
            }
        }
        persistPosition()
    }

    private fun persistPosition() {
        progressCheckpoint.persist(player.currentMediaItem?.mediaId, player.duration,
            player.currentPosition, ended = player.playbackState == Player.STATE_ENDED)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistPosition()
        if (!PlaybackPolicy.mayContinueHidden(prefs.backgroundPlaybackOptions, hiddenReason, audioOnly)) {
            pauseAllPlayersAndStopSelf()
        } else {
            super.onTaskRemoved(rootIntent)
        }
    }

    override fun onDestroy() {
        artworkScope.cancel()
        handler.removeCallbacks(progressSaver)
        sharedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        unregisterReceiver(screenReceiver)
        persistPosition()
        session?.release()
        session = null
        player.release()
        super.onDestroy()
    }

    companion object {
        internal const val ACTION_RESUME = "com.local.videolib.player.RESUME"
        internal const val ACTION_HOLD_URI = "com.local.videolib.player.HOLD_URI"
        internal const val COMMAND_OPEN = "com.local.videolib.player.OPEN"
        internal const val COMMAND_VISIBILITY = "com.local.videolib.player.VISIBILITY"
        internal const val COMMAND_AUDIO = "com.local.videolib.player.AUDIO"
        internal const val COMMAND_ATTACH_SUBTITLE = "com.local.videolib.player.ATTACH_SUBTITLE"
        internal const val COMMAND_SUBTITLE_DELAY = "com.local.videolib.player.SUBTITLE_DELAY"
        internal const val ARG_MEDIA_KEY = "media_key"
        internal const val ARG_SUBTITLE_FILE = "subtitle_file"
        internal const val ARG_SUBTITLE_MIME = "subtitle_mime"
        internal const val ARG_SUBTITLE_LABEL = "subtitle_label"
        internal const val ARG_SUBTITLE_DELAY = "subtitle_delay"
        private const val EXTERNAL_SUBTITLE_ID = "videolib-external-subtitle"
        internal const val ARG_URI = "uri"
        internal const val ARG_ID = "id"
        internal const val ARG_EXTERNAL = "external"
        internal const val ARG_LIBRARY_WINDOW = "library_window"
        internal const val ARG_TITLE = "title"
        internal const val ARG_VISIBLE = "visible"
        internal const val ARG_EXIT_REASON = "exit_reason"
        private val BACKGROUND_KEYS = setOf(
            "background_playback", "background_continue_on_return",
            "background_continue_on_home", "background_continue_on_screen_off",
        )
    }
}
