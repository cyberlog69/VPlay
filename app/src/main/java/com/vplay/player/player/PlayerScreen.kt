@file:OptIn(UnstableApi::class)

package com.vplay.player.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.vplay.player.MainActivity
import com.vplay.player.R
import com.vplay.player.data.PlaybackSession
import com.vplay.player.data.PlayerPrefs
import com.vplay.player.data.VideoItem
import com.vplay.player.util.findActivity
import com.vplay.player.util.formatDuration
import com.vplay.player.util.formatSeekDelta
import com.vplay.player.util.formatSize
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class DragMode { NONE, SEEK, VERTICAL, ZOOM }

@Composable
fun PlayerScreen(
    session: PlaybackSession,
    prefs: PlayerPrefs,
    onBack: () -> Unit,
) {
    val playlist = remember(session) {
        session.playlist.ifEmpty { listOf(session.video) }
    }
    var index by remember(session) {
        mutableIntStateOf(
            playlist.indexOfFirst { it.key == session.video.key }.coerceAtLeast(0),
        )
    }
    var softwareDecoder by remember(session) { mutableStateOf(prefs.softwareDecoder) }
    var pendingRestoreMs by remember(session) { mutableStateOf<Long?>(null) }

    key(softwareDecoder) {
        PlayerContent(
            playlist = playlist,
            index = index,
            prefs = prefs,
            softwareDecoder = softwareDecoder,
            initialPositionMs = pendingRestoreMs,
            onIndexChange = { index = it },
            onToggleDecoder = { positionMs ->
                pendingRestoreMs = positionMs
                val next = !softwareDecoder
                softwareDecoder = next
                prefs.updateSoftwareDecoder(next)
            },
            onBack = onBack,
        )
    }
}

@Composable
private fun PlayerContent(
    playlist: List<VideoItem>,
    index: Int,
    prefs: PlayerPrefs,
    softwareDecoder: Boolean,
    initialPositionMs: Long?,
    onIndexChange: (Int) -> Unit,
    onToggleDecoder: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val video = playlist[index]

    val latestVideo by rememberUpdatedState(video)
    val latestIndex by rememberUpdatedState(index)
    val latestPlaylist by rememberUpdatedState(playlist)
    val latestOnIndexChange by rememberUpdatedState(onIndexChange)
    val latestOnBack by rememberUpdatedState(onBack)

    val inPip by PlayerBridge.inPip.collectAsState()

    // A fresh player per composition; PlayerScreen re-keys on decoder changes.
    val player = remember { createExoPlayer(context, softwareDecoder) }

    var isPlaying by remember { mutableStateOf(false) }
    var playbackState by remember { mutableIntStateOf(Player.STATE_IDLE) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var tracksState by remember { mutableStateOf<Tracks?>(null) }
    var videoSize by remember { mutableStateOf(VideoSize.UNKNOWN) }
    var hdrKind by remember { mutableStateOf<HdrKind?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var speed by remember { mutableFloatStateOf(prefs.defaultSpeed) }
    var speedBeforeBoost by remember { mutableFloatStateOf(prefs.defaultSpeed) }
    var boosting by remember { mutableStateOf(false) }

    var resizeMode by remember { mutableStateOf(ResizeMode.FIT) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var zoomOffset by remember { mutableStateOf(Offset.Zero) }

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var showUnlock by remember { mutableStateOf(false) }
    var unlockTick by remember { mutableIntStateOf(0) }
    var scrubTarget by remember { mutableStateOf<Long?>(null) }

    var hud by remember { mutableStateOf<PlayerHud?>(null) }
    var hudSeq by remember { mutableIntStateOf(0) }
    var suppressNextTap by remember { mutableStateOf(false) }
    var boostTick by remember { mutableIntStateOf(0) }

    var externalSubtitle by remember { mutableStateOf<ExternalSubtitle?>(null) }
    var pendingExternalSelect by remember { mutableStateOf<ExternalSubtitle?>(null) }
    var pendingRestore by remember { mutableStateOf(initialPositionMs) }

    var showSpeedSheet by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showResizeSheet by remember { mutableStateOf(false) }

    // ---- Window brightness / audio volume / system bars ----
    val window = activity?.window
    val initialBrightness = remember { window?.attributes?.screenBrightness ?: -1f }
    val systemBrightness = remember {
        val raw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)
        (raw / 255f).coerceIn(0.01f, 1f)
    }
    var brightness by remember {
        mutableFloatStateOf(if (initialBrightness >= 0f) initialBrightness else systemBrightness)
    }
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var volumeFraction by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }

    fun applyBrightness(value: Float) {
        val v = value.coerceIn(0.01f, 1f)
        brightness = v
        window?.let { w ->
            val lp = w.attributes
            lp.screenBrightness = v
            w.attributes = lp
        }
    }

    fun currentVolumeFraction(): Float =
        audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume

    fun applyVolume(value: Float) {
        val v = value.coerceIn(0f, 1f)
        val idx = (v * maxVolume).roundToInt().coerceIn(0, maxVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, idx, 0)
        volumeFraction = idx.toFloat() / maxVolume
    }

    DisposableEffect(Unit) {
        val w = activity?.window
        val controller = w?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            w?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = initialBrightness
                win.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // ---- Helpers that touch the player ----
    fun bump() {
        interactionTick++
    }

    fun showHud(kind: HudKind, title: String, subtitle: String? = null, progress: Float? = null) {
        hudSeq++
        hud = PlayerHud(hudSeq, kind, title, subtitle, progress)
    }

    fun persistProgress() {
        if (player.playbackState == Player.STATE_IDLE) return
        val key = latestVideo.key
        if (player.playbackState == Player.STATE_ENDED) {
            prefs.clearProgress(key)
            return
        }
        val d = player.duration
        val dur = if (d != C.TIME_UNSET && d > 0L) d else durationMs
        val pos = player.currentPosition
        if (pos > 0L && dur > 0L) {
            prefs.saveProgress(key, pos, dur)
        }
    }

    fun togglePlayPause() {
        when {
            errorMessage != null -> {
                errorMessage = null
                player.prepare()
                player.play()
            }
            playbackState == Player.STATE_ENDED -> {
                player.seekTo(0L)
                player.play()
            }
            player.isPlaying -> player.pause()
            else -> {
                if (playbackState == Player.STATE_IDLE) player.prepare()
                player.play()
            }
        }
        bump()
    }

    fun seekToMs(target: Long) {
        val max = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val clamped = target.coerceIn(0L, max)
        player.seekTo(clamped)
        positionMs = clamped
        scrubTarget = null
        bump()
    }

    fun seekBy(delta: Long) {
        val max = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (player.currentPosition.coerceAtLeast(0L) + delta).coerceIn(0L, max)
        seekToMs(target)
        showHud(HudKind.SEEK, formatSeekDelta(delta), formatDuration(target))
    }

    fun applySpeed(newSpeed: Float) {
        speed = newSpeed
        if (!boosting) player.setPlaybackSpeed(newSpeed)
        bump()
    }

    fun startBoost() {
        if (boosting) return
        boosting = true
        speedBeforeBoost = speed
        player.setPlaybackSpeed(2f)
    }

    fun endBoost() {
        if (!boosting) return
        boosting = false
        player.setPlaybackSpeed(speedBeforeBoost)
        boostTick++
    }

    fun resetZoom() {
        zoomScale = 1f
        zoomOffset = Offset.Zero
        bump()
    }

    fun applyZoom(zoomChange: Float, panChange: Offset, viewWidth: Int, viewHeight: Int) {
        val newScale = (zoomScale * zoomChange).coerceIn(1f, 3f)
        if (newScale <= 1.01f) {
            zoomScale = 1f
            zoomOffset = Offset.Zero
        } else {
            val currentRelative = if (zoomScale > 0f) zoomOffset / zoomScale else Offset.Zero
            val candidate = currentRelative * newScale + panChange
            val maxX = viewWidth * (newScale - 1f) / 2f
            val maxY = viewHeight * (newScale - 1f) / 2f
            zoomOffset = Offset(
                candidate.x.coerceIn(-maxX, maxX),
                candidate.y.coerceIn(-maxY, maxY),
            )
            zoomScale = newScale
        }
    }

    fun selectText(gi: Int, ti: Int) {
        val group = textGroups(tracksState).getOrNull(gi) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, ti))
            .build()
        bump()
    }

    fun disableText() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        bump()
    }

    fun selectAudio(gi: Int, ti: Int) {
        val group = audioGroups(tracksState).getOrNull(gi) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, ti))
            .build()
        bump()
    }

    fun applyExternalSubtitle(sub: ExternalSubtitle) {
        externalSubtitle = sub
        pendingExternalSelect = sub
        val resumeAt = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        // Re-attaching tracks restarts the media item, so carry position and play state over.
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        player.setMediaItem(buildMediaItem(latestVideo, sub), false)
        player.prepare()
        if (resumeAt > 0L) player.seekTo(resumeAt)
        player.playWhenReady = wasPlaying
        showHud(HudKind.TEXT, "Subtitle loaded", sub.name)
        bump()
    }

    fun goToIndex(newIndex: Int) {
        if (newIndex !in playlist.indices || newIndex == index) return
        persistProgress()
        onIndexChange(newIndex)
    }

    fun closeAndLaunchSubtitlePicker() {
        showTracksSheet = false
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "Subtitle"
            val mime = subtitleMimeFor(name)
            if (mime == null) {
                Toast.makeText(
                    context,
                    "Unsupported subtitle format. Use .srt, .vtt, .ass or .ttml",
                    Toast.LENGTH_LONG,
                ).show()
            } else {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                applyExternalSubtitle(
                    ExternalSubtitle(
                        uri = uri,
                        name = name,
                        mime = mime,
                        id = "ext_${System.currentTimeMillis()}",
                    ),
                )
            }
        }
    }

    fun launchSubtitlePicker() {
        closeAndLaunchSubtitlePicker()
        runCatching { subtitlePicker.launch(arrayOf("*/*")) }
    }

    fun enterPip() {
        (activity as? MainActivity)?.enterPip()
    }

    fun rotateScreen() {
        val act = activity ?: return
        val landscape = act.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        act.requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        bump()
    }

    // ---- Player listeners ----
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                PlayerBridge.isPlaying = playing
                if (!playing) persistProgress()
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                when (state) {
                    Player.STATE_ENDED -> {
                        prefs.clearProgress(latestVideo.key)
                        PlayerBridge.isPlaying = false
                        val i = latestIndex
                        if (i < latestPlaylist.lastIndex) {
                            latestOnIndexChange(i + 1)
                        } else {
                            controlsVisible = true
                        }
                    }
                    Player.STATE_READY -> {
                        errorMessage = null
                        val d = player.duration
                        if (d != C.TIME_UNSET && d > 0L) durationMs = d
                    }
                    else -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                errorMessage = "${error.errorCodeName}: ${error.message ?: "Playback failed"}"
                controlsVisible = true
            }

            override fun onTracksChanged(tracks: Tracks) {
                tracksState = tracks
                hdrKind = hdrKindFor(selectedVideoFormat(tracks))
                val pending = pendingExternalSelect ?: return
                val groups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                // Tracks can arrive empty while the new media item is still preparing; wait for them.
                if (groups.isEmpty()) return
                val match = groups.firstOrNull { g ->
                    (0 until g.length).any { g.getTrackFormat(it).id == pending.id }
                } ?: groups.lastOrNull() ?: return
                pendingExternalSelect = null
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .addOverride(TrackSelectionOverride(match.mediaTrackGroup, 0))
                    .build()
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
                if (size.width > 0 && size.height > 0) {
                    PlayerBridge.aspectRatio =
                        size.width * size.pixelWidthHeightRatio / size.height.toFloat()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            persistProgress()
            PlayerBridge.isPlaying = false
            player.release()
        }
    }

    // Loads the current video whenever the playlist position changes.
    LaunchedEffect(player, video.key) {
        errorMessage = null
        val saved = pendingRestore ?: if (prefs.autoResume) prefs.resumePosition(video.key) else 0L
        pendingRestore = null
        externalSubtitle = null
        pendingExternalSelect = null
        zoomScale = 1f
        zoomOffset = Offset.Zero
        boosting = false
        locked = false
        showUnlock = false
        scrubTarget = null
        hud = null
        hdrKind = null
        durationMs = 0L
        positionMs = saved.coerceAtLeast(0L)
        bufferedMs = positionMs
        controlsVisible = true

        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .setSelectUndeterminedTextLanguage(true)
            .build()
        player.setMediaItem(buildMediaItem(video, null))
        player.prepare()
        if (saved > 0L) player.seekTo(saved)
        player.setPlaybackSpeed(speed)
        player.playWhenReady = true
        bump()
        if (saved >= PlayerPrefs.MIN_RESUME_MS && prefs.autoResume && prefs.resumeNotice) {
            showHud(HudKind.RESUME, "Resumed from ${formatDuration(saved)}")
        }
    }

    // Pause in the background and restore on return.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        var resumeOnStart = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    resumeOnStart = player.playWhenReady &&
                        player.playbackState != Player.STATE_ENDED &&
                        player.playbackState != Player.STATE_IDLE
                    persistProgress()
                    player.pause()
                }
                Lifecycle.Event.ON_START -> {
                    if (resumeOnStart) {
                        resumeOnStart = false
                        player.play()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> persistProgress()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Position polling for the seek bar.
    LaunchedEffect(player) {
        while (true) {
            val state = player.playbackState
            if (scrubTarget == null) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                bufferedMs = player.bufferedPosition.coerceAtLeast(0L)
                val d = player.duration
                if (d != C.TIME_UNSET && d > 0L && d != durationMs) durationMs = d
                if (state == Player.STATE_ENDED && durationMs > 0L) positionMs = durationMs
            }
            delay(if (player.isPlaying) 250L else 500L)
        }
    }

    // Auto-hide HUD, unlock button and controls.
    LaunchedEffect(hud?.id) {
        if (hud != null) {
            delay(1000L)
            hud = null
        }
    }
    LaunchedEffect(showUnlock, unlockTick, locked) {
        if (showUnlock && locked) {
            delay(2600L)
            showUnlock = false
        }
    }
    // After a speed boost, drop the stale tap guard once the tap detector's timeout has passed.
    LaunchedEffect(boostTick, boosting) {
        if (!boosting && boostTick > 0) {
            delay(500L)
            suppressNextTap = false
        }
    }
    LaunchedEffect(
        controlsVisible, isPlaying, interactionTick,
        showSpeedSheet, showTracksSheet, showResizeSheet, locked, errorMessage,
    ) {
        if (controlsVisible && isPlaying &&
            !showSpeedSheet && !showTracksSheet && !showResizeSheet &&
            !locked && errorMessage == null
        ) {
            delay(3800L)
            controlsVisible = false
        }
    }
    LaunchedEffect(inPip) {
        if (inPip) {
            showSpeedSheet = false
            showTracksSheet = false
            showResizeSheet = false
        }
    }

    val isBuffering = playbackState == Player.STATE_BUFFERING
    val ended = playbackState == Player.STATE_ENDED
    val canPip = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Hardware SurfaceView so HDR (HDR10, HLG, Dolby Vision) reaches the display untouched.
        // Zoom transforms the SurfaceView itself, which Android N+ moves and scales with the window.
        AndroidView(
            factory = { ctx ->
                val view = LayoutInflater.from(ctx)
                    .inflate(R.layout.view_player, null) as PlayerView
                view.useController = false
                view.setShutterBackgroundColor(android.graphics.Color.BLACK)
                view.setKeepContentOnPlayerReset(true)
                view
            },
            update = { view ->
                if (view.player !== player) view.player = player
                if (view.resizeMode != resizeMode.media3Mode) view.resizeMode = resizeMode.media3Mode
                view.videoSurfaceView?.let { surface ->
                    surface.scaleX = zoomScale
                    surface.scaleY = zoomScale
                    surface.translationX = zoomOffset.x
                    surface.translationY = zoomOffset.y
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!inPip) {
            // Gesture layer: taps/double taps first, then drags/pinch/long press.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (suppressNextTap) {
                                    suppressNextTap = false
                                } else if (locked) {
                                    showUnlock = true
                                    unlockTick++
                                } else if (controlsVisible) {
                                    controlsVisible = false
                                } else {
                                    controlsVisible = true
                                    bump()
                                }
                            },
                            onDoubleTap = { offset ->
                                if (suppressNextTap) {
                                    suppressNextTap = false
                                } else if (!locked && errorMessage == null) {
                                    val forward = offset.x >= size.width / 2f
                                    seekBy(if (forward) SEEK_STEP_MS else -SEEK_STEP_MS)
                                }
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            var pointerId = down.id
                            var mode = DragMode.NONE
                            var total = Offset.Zero
                            var verticalLeft = true
                            var verticalBase = 0f
                            var seekStart = 0L
                            var seekTarget = 0L

                            while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) {
                                        if (mode == DragMode.SEEK) seekToMs(seekTarget)
                                        break
                                    }
                                    if (locked || boosting) continue

                                    if (pressed.size >= 2) {
                                        if (mode == DragMode.SEEK) seekToMs(seekTarget)
                                        if (mode != DragMode.ZOOM) {
                                            mode = DragMode.ZOOM
                                            continue
                                        }
                                        val zoom = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        if (zoom != 1f || pan != Offset.Zero) {
                                            applyZoom(zoom, pan, size.width, size.height)
                                            showHud(
                                                HudKind.ZOOM,
                                                String.format(Locale.US, "%.1f×", zoomScale),
                                                "Pinch to zoom · drag with two fingers to pan",
                                            )
                                            event.changes.forEach { c -> if (c.position != c.previousPosition) c.consume() }
                                        }
                                        continue
                                    }

                                    val change = event.changes.firstOrNull { it.id == pointerId && it.pressed }
                                        ?: pressed.first().also { pointerId = it.id }
                                    val delta = change.position - change.previousPosition

                                    if (mode == DragMode.NONE) {
                                        total += delta
                                        if (total.getDistance() > slop) {
                                            mode = if (abs(total.x) > abs(total.y)) {
                                                DragMode.SEEK
                                            } else {
                                                DragMode.VERTICAL
                                            }
                                            if (mode == DragMode.SEEK) {
                                                seekStart = player.currentPosition.coerceAtLeast(0L)
                                                seekTarget = seekStart
                                            } else {
                                                verticalLeft = startPos.x < size.width / 2f
                                                verticalBase = if (verticalLeft) {
                                                    brightness
                                                } else {
                                                    currentVolumeFraction()
                                                }
                                            }
                                        }
                                    } else {
                                        total += delta
                                    }

                                    when (mode) {
                                        DragMode.SEEK -> {
                                            val d = durationMs
                                            val span = if (d > 0L) {
                                                minOf(90_000L, maxOf(15_000L, d / 2L))
                                            } else {
                                                90_000L
                                            }
                                            val rawDelta = (total.x / size.width.toFloat()) * span
                                            val max = if (d > 0L) d else Long.MAX_VALUE
                                            val target = (seekStart + rawDelta.toLong()).coerceIn(0L, max)
                                            seekTarget = target
                                            scrubTarget = target
                                            showHud(
                                                HudKind.SEEK,
                                                formatDuration(target),
                                                formatSeekDelta(target - seekStart),
                                            )
                                            if (delta != Offset.Zero) change.consume()
                                        }

                                        DragMode.VERTICAL -> {
                                            val fracDelta = -(total.y / size.height.toFloat()) * 1.5f
                                            if (verticalLeft) {
                                                val v = (verticalBase + fracDelta).coerceIn(0.01f, 1f)
                                                applyBrightness(v)
                                                showHud(
                                                    HudKind.BRIGHTNESS,
                                                    "${(v * 100).roundToInt()}%",
                                                    "Brightness",
                                                    progress = v,
                                                )
                                            } else {
                                                val v = (verticalBase + fracDelta).coerceIn(0f, 1f)
                                                applyVolume(v)
                                                showHud(
                                                    if (v <= 0.001f) HudKind.MUTE else HudKind.VOLUME,
                                                    "${(v * 100).roundToInt()}%",
                                                    "Volume",
                                                    progress = v,
                                                )
                                            }
                                            if (delta != Offset.Zero) change.consume()
                                        }

                                        else -> Unit
                                    }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        // Long press → temporary 2x speed boost; restored on finger up.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val longPress = awaitLongPressOrCancellation(down.id)
                            if (longPress != null && !locked) {
                                suppressNextTap = true
                                startBoost()
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.none { it.pressed }) break
                                    }
                                } finally {
                                    endBoost()
                                }
                            }
                        }
                    },
            )

            // Center HUD (seek, volume, brightness, zoom, resume notice).
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GestureHudOverlay(hud = hud)
            }

            CenterPlayButton(
                visible = controlsVisible && !locked && !isBuffering && errorMessage == null && !boosting,
                ended = ended,
                isPlaying = isPlaying,
                onClick = { togglePlayPause() },
            )

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BufferingOverlay(visible = isBuffering && errorMessage == null)
            }

            SpeedBoostPill(
                visible = boosting,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp),
            )

            AnimatedVisibility(
                visible = controlsVisible && !locked,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(220)),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val subtitleLine = buildString {
                        append(index + 1)
                        append(" / ")
                        append(playlist.size)
                        if (video.width > 0 && video.height > 0) {
                            append("  ·  ")
                            append(video.width)
                            append("×")
                            append(video.height)
                        }
                        if (video.sizeBytes > 0) {
                            append("  ·  ")
                            append(formatSize(video.sizeBytes))
                        }
                        if (softwareDecoder) append("  ·  SW decode")
                    }
                    PlayerTopBar(
                        title = video.title,
                        subtitle = subtitleLine,
                        hdrLabel = hdrKind?.label,
                        onBack = {
                            persistProgress()
                            latestOnBack()
                        },
                        onRotate = { rotateScreen() },
                        canPip = canPip,
                        onEnterPip = { enterPip() },
                        onOpenSubtitle = { launchSubtitlePicker() },
                        softwareDecoder = softwareDecoder,
                        onToggleDecoder = { onToggleDecoder(player.currentPosition.coerceAtLeast(0L)) },
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                    PlayerBottomBar(
                        isPlaying = isPlaying,
                        ended = ended,
                        positionMs = positionMs,
                        bufferedMs = bufferedMs,
                        durationMs = durationMs,
                        scrubTargetMs = scrubTarget,
                        speed = speed,
                        resizeMode = resizeMode,
                        zoomScale = zoomScale,
                        hasPrev = index > 0,
                        hasNext = index < playlist.lastIndex,
                        onPlayPause = { togglePlayPause() },
                        onPrev = { goToIndex(index - 1) },
                        onNext = { goToIndex(index + 1) },
                        onSeekBy = { delta -> seekBy(delta) },
                        onScrubStart = {
                            scrubTarget = positionMs
                            bump()
                        },
                        onScrub = { ms ->
                            scrubTarget = ms
                            bump()
                        },
                        onScrubEnd = { ms ->
                            scrubTarget = null
                            seekToMs(ms)
                        },
                        onSpeedClick = {
                            showSpeedSheet = true
                            bump()
                        },
                        onTracksClick = {
                            showTracksSheet = true
                            bump()
                        },
                        onResizeClick = {
                            showResizeSheet = true
                            bump()
                        },
                        onResetZoom = { resetZoom() },
                        onLock = {
                            locked = true
                            controlsVisible = false
                            showUnlock = false
                            showHud(HudKind.TEXT, "Controls locked", "Tap the screen to unlock")
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            UnlockButton(
                visible = locked && showUnlock,
                onUnlock = {
                    locked = false
                    showUnlock = false
                    controlsVisible = true
                    bump()
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp),
            )

            val error = errorMessage
            if (error != null) {
                ErrorOverlay(
                    message = error,
                    softwareDecoder = softwareDecoder,
                    onRetry = {
                        errorMessage = null
                        player.prepare()
                        player.play()
                    },
                    onTrySoftware = {
                        onToggleDecoder(player.currentPosition.coerceAtLeast(0L))
                    },
                    onBack = {
                        persistProgress()
                        latestOnBack()
                    },
                )
            }
        }
    }

    if (!inPip && showSpeedSheet) {
        PlayerSpeedSheet(
            currentSpeed = speed,
            onSelect = { newSpeed ->
                applySpeed(newSpeed)
                showSpeedSheet = false
            },
            onDismiss = { showSpeedSheet = false },
        )
    }
    if (!inPip && showTracksSheet) {
        PlayerTracksSheet(
            tracks = tracksState,
            onSelectAudio = { gi, ti -> selectAudio(gi, ti) },
            onSelectText = { gi, ti -> selectText(gi, ti) },
            onDisableText = { disableText() },
            onOpenSubtitleFile = { launchSubtitlePicker() },
            onDismiss = { showTracksSheet = false },
        )
    }
    if (!inPip && showResizeSheet) {
        PlayerResizeSheet(
            current = resizeMode,
            onSelect = { mode ->
                resizeMode = mode
                resetZoom()
                showResizeSheet = false
            },
            onDismiss = { showResizeSheet = false },
        )
    }
}

private fun createExoPlayer(context: Context, softwareDecoder: Boolean): ExoPlayer {
    val selector = if (softwareDecoder) MediaCodecSelector.PREFER_SOFTWARE else MediaCodecSelector.DEFAULT
    // The bundled FFmpeg audio renderer (FfmpegAudioRenderer) is picked up reflectively by
    // DefaultRenderersFactory. ON uses it only when no platform decoder exists (E-AC-3, AC-3,
    // DTS, TrueHD, ...); PREFER puts it ahead of platform decoders in software decoder mode.
    val extensionMode = if (softwareDecoder) {
        DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
    } else {
        DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
    }
    val renderersFactory = DefaultRenderersFactory(context)
        .setEnableDecoderFallback(true)
        .setMediaCodecSelector(selector)
        .setExtensionRendererMode(extensionMode)
    val trackSelector = DefaultTrackSelector(context)
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(20_000, 50_000, 1_000, 2_000)
        .build()
    val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    return ExoPlayer.Builder(context, renderersFactory)
        .setTrackSelector(trackSelector)
        .setLoadControl(loadControl)
        .setAudioAttributes(audioAttributes, true)
        .setHandleAudioBecomingNoisy(true)
        .build()
}

private fun buildMediaItem(video: VideoItem, subtitle: ExternalSubtitle?): MediaItem {
    val builder = MediaItem.Builder()
        .setUri(video.uri)
        .setMediaId(video.key)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(video.title).build())
    if (subtitle != null) {
        val config = MediaItem.SubtitleConfiguration.Builder(subtitle.uri)
            .setMimeType(subtitle.mime)
            .setLanguage("und")
            .setLabel(subtitle.name)
            .setId(subtitle.id)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        builder.setSubtitleConfigurations(listOf(config))
    }
    return builder.build()
}
