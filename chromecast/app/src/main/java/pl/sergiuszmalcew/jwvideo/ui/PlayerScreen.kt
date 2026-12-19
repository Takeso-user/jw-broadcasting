package pl.sergiuszmalcew.jwvideo.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.SurfaceView
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import pl.sergiuszmalcew.jwvideo.data.ImageLoader
import pl.sergiuszmalcew.jwvideo.data.JwApiClient
import pl.sergiuszmalcew.jwvideo.data.LanguageItem
import pl.sergiuszmalcew.jwvideo.data.MediaFile
import pl.sergiuszmalcew.jwvideo.data.MediaItem
import pl.sergiuszmalcew.jwvideo.data.SubtitleCue
import pl.sergiuszmalcew.jwvideo.data.formatDuration
import pl.sergiuszmalcew.jwvideo.data.getBestImage
import pl.sergiuszmalcew.jwvideo.data.getSubtitleUrl
import pl.sergiuszmalcew.jwvideo.data.getVideoStreams
import pl.sergiuszmalcew.jwvideo.data.parseWebVtt
import pl.sergiuszmalcew.jwvideo.data.pickStreamByQuality
import pl.sergiuszmalcew.jwvideo.data.sortLanguagesWithPopular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(
    session: PlayerSession,
    api: JwApiClient,
    imageLoader: ImageLoader,
    languages: List<LanguageItem>,
    preferredQuality: String,
    subtitlesEnabled: Boolean,
    onQualityChanged: (String) -> Unit,
    onSubtitlesChanged: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val layout = LocalAppLayout.current
    val scope = rememberCoroutineScope()
    var isLandscapeForced by remember { mutableStateOf(false) }

    var playlist by remember(session) { mutableStateOf(session.playlist) }
    var currentIndex by remember(session) { mutableIntStateOf(session.startIndex) }
    var currentLangCode by remember(session) { mutableStateOf(session.langCode) }
    var currentMedia by remember(session) { mutableStateOf<MediaItem?>(session.playlist.getOrNull(session.startIndex)) }
    var streams by remember { mutableStateOf<List<MediaFile>>(emptyList()) }
    var activeStream by remember { mutableStateOf<MediaFile?>(null) }
    var playbackRate by remember { mutableFloatStateOf(1.0f) }
    var isMuted by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var spinnerText by remember { mutableStateOf("Подключение к потоку…") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedPct by remember { mutableFloatStateOf(0f) }
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }

    var subtitleCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var hasSubtitles by remember { mutableStateOf(false) }

    var hudVisible by remember { mutableStateOf(true) }
    var activeDrawer by remember { mutableStateOf<PlayerDrawer?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var loadRequestId by remember { mutableIntStateOf(0) }
    var timelineFocused by remember { mutableStateOf(false) }

    val playPauseFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    val drawerFocus = remember { FocusRequester() }
    val hiddenHudFocus = remember { FocusRequester() }
    val backBtnFocus = remember { FocusRequester() }
    val timelineFocus = remember { FocusRequester() }
    val ctrlReqMap = remember {
        mapOf(
            "prev" to FocusRequester(),
            "rew5" to FocusRequester(),
            "playPause" to playPauseFocus,
            "fwd15" to FocusRequester(),
            "next" to FocusRequester(),
            "mute" to FocusRequester(),
            "cc" to FocusRequester(),
            "speed" to FocusRequester(),
            "quality" to FocusRequester(),
            "language" to FocusRequester(),
            "playlist" to FocusRequester(),
        )
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
        }
    }

    val mediaSession = remember(exoPlayer) {
        MediaSession.Builder(context, exoPlayer)
            .setId("jw_video_tv_${System.currentTimeMillis()}")
            .build()
    }

    fun showToast(msg: String) {
        toastMessage = msg
    }

    fun bumpHud() {
        hudVisible = true
        hudInteractionTick++
    }

    fun loadPlaylistItem(
        index: Int,
        langOverride: String? = null,
        resumeTimeMs: Long = 0L,
        shouldPlay: Boolean = true,
    ) {
        if (index !in playlist.indices) return
        currentIndex = index
        val reqId = ++loadRequestId
        val targetLang = langOverride ?: currentLangCode

        errorMessage = null
        isBuffering = true
        spinnerText = "Подготовка стрима…"

        scope.launch {
            try {
                var item = playlist[index]
                val naturalKey = item.languageAgnosticNaturalKey ?: item.naturalKey
                val needsFetch = item.files.isNullOrEmpty() ||
                    item.availableLanguages.isNullOrEmpty() ||
                    (langOverride != null && langOverride != item.loadedLangCode)

                if (needsFetch && !naturalKey.isNullOrBlank()) {
                    val fetched = api.fetchMediaItem(targetLang, naturalKey)
                    if (reqId != loadRequestId) return@launch
                    if (fetched != null) {
                        item = fetched.copy(loadedLangCode = targetLang)
                        if (langOverride == null || langOverride == session.langCode) {
                            playlist = playlist.toMutableList().also { it[index] = item }
                        }
                    }
                }

                currentMedia = item
                currentLangCode = targetLang
                val availableStreams = getVideoStreams(item)
                streams = availableStreams
                if (availableStreams.isEmpty()) {
                    throw IllegalStateException("Для этого видео нет доступных потоков на выбранном языке")
                }

                val picked = pickStreamByQuality(availableStreams, preferredQuality)
                    ?: throw IllegalStateException("Нет доступного видеопотока")
                activeStream = picked

                val streamUrl = picked.progressiveDownloadURL.orEmpty()
                exoPlayer.setMediaItem(ExoMediaItem.fromUri(streamUrl))
                exoPlayer.prepare()
                if (resumeTimeMs > 0L) {
                    exoPlayer.seekTo(resumeTimeMs)
                }
                exoPlayer.setPlaybackSpeed(playbackRate)
                exoPlayer.playWhenReady = shouldPlay
                exoPlayer.volume = if (isMuted) 0f else 1f

                val vttUrl = getSubtitleUrl(item, picked)
                hasSubtitles = !vttUrl.isNullOrBlank()
                subtitleCues = emptyList()
                if (!vttUrl.isNullOrBlank() && subtitlesEnabled) {
                    runCatching { api.fetchText(vttUrl) }
                        .onSuccess { raw ->
                            if (reqId == loadRequestId) {
                                subtitleCues = parseWebVtt(raw)
                            }
                        }
                        .onFailure {
                            if (reqId == loadRequestId) showToast("Субтитры недоступны")
                        }
                }
            } catch (t: Throwable) {
                if (reqId != loadRequestId) return@launch
                isBuffering = false
                errorMessage = t.message ?: "Не удалось загрузить видео"
                hudVisible = true
            }
        }
    }

    fun syncSubtitlesOnly(enabled: Boolean) {
        scope.launch {
            val vttUrl = getSubtitleUrl(currentMedia, activeStream)
            hasSubtitles = !vttUrl.isNullOrBlank()
            if (!enabled || vttUrl.isNullOrBlank()) {
                subtitleCues = emptyList()
                return@launch
            }
            runCatching { api.fetchText(vttUrl) }
                .onSuccess { raw -> subtitleCues = parseWebVtt(raw) }
                .onFailure { showToast("Субтитры недоступны") }
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            showToast("⏸ Пауза")
        } else {
            exoPlayer.play()
            showToast("▶ Воспроизведение")
        }
        bumpHud()
    }

    fun seekBySeconds(deltaSec: Int) {
        val total = exoPlayer.duration.takeIf { it > 0 } ?: ((currentMedia?.duration ?: 0.0) * 1000.0).toLong()
        if (total <= 0L) return
        val next = PlayerLogic.clampSeekPositionMs(exoPlayer.currentPosition, deltaSec * 1000L, total)
        exoPlayer.seekTo(next)
        positionMs = next
        showToast(if (deltaSec > 0) "+$deltaSec сек" else "$deltaSec сек")
        bumpHud()
    }

    fun toggleMute() {
        isMuted = !isMuted
        exoPlayer.volume = if (isMuted) 0f else 1f
        showToast(if (isMuted) "🔇 Звук выключен" else "🔊 Звук включён")
        bumpHud()
    }

    fun playNext() {
        val nextIdx = PlayerLogic.resolveNextIndex(currentIndex, playlist.size) ?: return
        loadPlaylistItem(nextIdx)
    }

    fun playPrevious() {
        val target = PlayerLogic.resolvePreviousAction(exoPlayer.currentPosition, currentIndex) ?: return
        if (target == currentIndex) {
            exoPlayer.seekTo(0L)
            positionMs = 0L
            showToast("С начала")
            bumpHud()
        } else {
            loadPlaylistItem(target)
        }
    }

    fun handleBack(): Boolean {
        return when (PlayerLogic.resolveBackOutcome(activeDrawer, hudVisible, errorMessage != null)) {
            PlayerBackOutcome.CLOSE_DRAWER -> {
                activeDrawer = null
                true
            }
            PlayerBackOutcome.HIDE_HUD -> {
                hudVisible = false
                true
            }
            PlayerBackOutcome.EXIT_PLAYER -> {
                onClose()
                true
            }
        }
    }

    // Keep screen awake while player is active
    DisposableEffect(context) {
        val activity = context as? Activity
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Immersive fullscreen & orientation cleanup on phones/tablets
    DisposableEffect(context, layout.isTv) {
        val activity = context as? Activity
        val window = activity?.window
        val controller = if (!layout.isTv && window != null) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            null
        }
        onDispose {
            if (!layout.isTv) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    fun toggleLandscape() {
        val activity = context as? Activity ?: return
        val next = !isLandscapeForced
        isLandscapeForced = next
        activity.requestedOrientation = if (next) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        bumpHud()
    }

    // ExoPlayer listener + proper lifecycle cleanup
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isBuffering = true
                        spinnerText = "Буферизация…"
                    }
                    Player.STATE_READY -> {
                        isBuffering = false
                        val d = exoPlayer.duration
                        if (d > 0) durationMs = d
                    }
                    Player.STATE_ENDED -> {
                        isBuffering = false
                        val nextIdx = PlayerLogic.resolveNextIndex(currentIndex, playlist.size)
                        if (nextIdx != null) {
                            showToast("Следующее видео…")
                            loadPlaylistItem(nextIdx)
                        } else {
                            hudVisible = true
                        }
                    }
                    Player.STATE_IDLE -> Unit
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing && errorMessage == null) {
                    hudVisible = true
                } else if (playing) {
                    bumpHud()
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoAspectRatio = videoSize.width.toFloat() / videoSize.height.toFloat()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMessage = "Ошибка воспроизведения потока. Проверьте подключение к сети или смените качество."
                hudVisible = true
            }
        }

        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            mediaSession.release()
            exoPlayer.release()
        }
    }

    // Keep focus deterministic across error, side drawer, visible HUD, and hidden HUD states on TV
    LaunchedEffect(hudVisible, activeDrawer, errorMessage, layout.isTv) {
        if (!layout.isTv) return@LaunchedEffect
        withFrameNanos { }
        when (TvFocusLogic.resolvePlayerFocusTarget(errorMessage != null, activeDrawer != null, hudVisible)) {
            PlayerFocusTarget.ERROR_RETRY -> runCatching { retryFocus.requestFocus() }
            PlayerFocusTarget.DRAWER_ITEM -> runCatching { drawerFocus.requestFocus() }
            PlayerFocusTarget.HUD_PLAY_PAUSE -> runCatching { playPauseFocus.requestFocus() }
            PlayerFocusTarget.HIDDEN_HUD_SINK -> runCatching { hiddenHudFocus.requestFocus() }
        }
    }

    // Initial load
    LaunchedEffect(session) {
        loadPlaylistItem(session.startIndex)
    }

    // Poll playback position + buffered progress smoothly while open
    LaunchedEffect(exoPlayer) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L) {
                durationMs = dur
                bufferedPct = (exoPlayer.bufferedPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            } else {
                durationMs = ((currentMedia?.duration ?: 0.0) * 1000.0).toLong()
            }
            delay(200L)
        }
    }

    // Auto-hide HUD after 4.5s while playing
    LaunchedEffect(hudVisible, isPlaying, activeDrawer, errorMessage, hudInteractionTick) {
        if (hudVisible && isPlaying && activeDrawer == null && errorMessage == null) {
            delay(4500L)
            hudVisible = false
        }
    }

    // Auto-dismiss toast after 1.6s
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(1600L)
            toastMessage = null
        }
    }

    val activeSubtitle = remember(subtitleCues, subtitlesEnabled, positionMs) {
        if (!subtitlesEnabled) null else PlayerLogic.activeSubtitleText(subtitleCues, positionMs)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { evt ->
                if (evt.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                when (evt.key) {
                    Key.Back, Key.Escape -> handleBack()
                    Key.MediaPlayPause -> {
                        togglePlayPause()
                        true
                    }
                    Key.MediaPlay -> {
                        exoPlayer.play()
                        bumpHud()
                        true
                    }
                    Key.MediaPause -> {
                        exoPlayer.pause()
                        bumpHud()
                        true
                    }
                    Key.MediaStop -> {
                        onClose()
                        true
                    }
                    Key.MediaFastForward -> {
                        seekBySeconds(15)
                        true
                    }
                    Key.MediaRewind -> {
                        seekBySeconds(-5)
                        true
                    }
                    Key.MediaNext -> {
                        playNext()
                        true
                    }
                    Key.MediaPrevious -> {
                        playPrevious()
                        true
                    }
                    else -> {
                        if (activeDrawer != null) {
                            false
                        } else if (!hudVisible) {
                            when (evt.key) {
                                Key.DirectionCenter, Key.Enter, Key.Spacebar -> {
                                    togglePlayPause()
                                    true
                                }
                                Key.DirectionLeft -> {
                                    seekBySeconds(-5)
                                    true
                                }
                                Key.DirectionRight -> {
                                    seekBySeconds(15)
                                    true
                                }
                                Key.DirectionUp, Key.DirectionDown -> {
                                    bumpHud()
                                    true
                                }
                                else -> false
                            }
                        } else if (timelineFocused) {
                            when (evt.key) {
                                Key.DirectionLeft -> {
                                    seekBySeconds(-10)
                                    true
                                }
                                Key.DirectionRight -> {
                                    seekBySeconds(10)
                                    true
                                }
                                Key.DirectionCenter, Key.Enter, Key.Spacebar -> {
                                    togglePlayPause()
                                    true
                                }
                                else -> {
                                    bumpHud()
                                    false
                                }
                            }
                        } else {
                            bumpHud()
                            false
                        }
                    }
                }
            },
    ) {
        // Hidden-HUD focus sink keeps root onPreviewKeyEvent active while HUD is hidden
        Box(
            modifier = Modifier
                .size(1.dp)
                .focusRequester(hiddenHudFocus)
                .focusProperties {
                    canFocus = !hudVisible && activeDrawer == null && errorMessage == null
                }
                .focusable(),
        )
        // Video SurfaceView centered with exact video aspect ratio (never crops on portrait phones)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (activeDrawer != null) {
                            activeDrawer = null
                        } else if (hudVisible) {
                            hudVisible = false
                        } else {
                            bumpHud()
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            val clampedAspect = videoAspectRatio.coerceIn(0.5f, 2.5f)
            val fitWidth = AdaptiveLayoutLogic.shouldFitVideoWidth(
                containerWidth = maxWidth.value,
                containerHeight = maxHeight.value,
                videoAspectRatio = clampedAspect,
            )
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).also { sv ->
                        exoPlayer.setVideoSurfaceView(sv)
                    }
                },
                modifier = if (fitWidth) {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(clampedAspect)
                } else {
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(clampedAspect)
                },
            )
        }

        // Subtitle overlay
        if (!activeSubtitle.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = if (layout.isCompact) {
                            if (hudVisible) 130.dp else 28.dp
                        } else {
                            if (hudVisible) 185.dp else 44.dp
                        },
                        start = if (layout.isCompact) 16.dp else 64.dp,
                        end = if (layout.isCompact) 16.dp else 64.dp,
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xC8000000))
                    .padding(horizontal = if (layout.isCompact) 12.dp else 18.dp, vertical = if (layout.isCompact) 6.dp else 9.dp),
            ) {
                Text(
                    text = activeSubtitle,
                    color = Color.White,
                    fontSize = if (layout.isCompact) 15.sp else 20.sp,
                    lineHeight = if (layout.isCompact) 20.sp else 26.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Buffering spinner
        if (isBuffering && errorMessage == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xCC0A0C10))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = TvColors.Accent, strokeWidth = 3.dp, modifier = Modifier.size(38.dp))
                Text(text = spinnerText, color = TvColors.TextPrimary, fontSize = 14.sp)
            }
        }

        // Toast pill
        if (!toastMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 88.dp)
                    .clip(RoundedCornerShape(TvDimens.PillCorner))
                    .background(Color(0xDE10131A))
                    .border(1.dp, TvColors.BorderStrong, RoundedCornerShape(TvDimens.PillCorner))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(text = toastMessage!!, color = TvColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Error overlay
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD908090C)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(horizontal = 56.dp),
                ) {
                    Text(
                        text = errorMessage!!,
                        color = TvColors.TextPrimary,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvPillButton(
                            text = "Повторить",
                            primary = true,
                            focusRequester = retryFocus,
                            onClick = { loadPlaylistItem(currentIndex, resumeTimeMs = positionMs) },
                        )
                        TvPillButton(
                            text = "Назад",
                            primary = false,
                            onClick = onClose,
                        )
                    }
                }
            }
        }

                // Player HUD
        if (hudVisible && errorMessage == null) {
            val langName = languages.firstOrNull { it.code == currentLangCode }?.displayName() ?: currentLangCode
            val qualityBadge = activeStream?.label ?: "HD"
            val posText = if (playlist.size > 1) "${currentIndex + 1} / ${playlist.size}" else ""
            val metaText = listOf(session.contextTitle, posText).filter { it.isNotBlank() }.joinToString("  ·  ")

            val prevEnabled = currentIndex > 0 || positionMs > 5_000L
            val nextEnabled = currentIndex < playlist.lastIndex
            val ccEnabled = hasSubtitles
            val playlistEnabled = playlist.size > 1
            val ctrlNeighbors = remember(prevEnabled, nextEnabled, ccEnabled, playlistEnabled) {
                TvFocusLogic.resolveLinearNeighbors(
                    listOf(
                        FocusSlot("prev", prevEnabled),
                        FocusSlot("rew5", true),
                        FocusSlot("playPause", true),
                        FocusSlot("fwd15", true),
                        FocusSlot("next", nextEnabled),
                        FocusSlot("mute", true),
                        FocusSlot("cc", ccEnabled),
                        FocusSlot("speed", true),
                        FocusSlot("quality", true),
                        FocusSlot("language", true),
                        FocusSlot("playlist", playlistEnabled),
                    ),
                )
            }

            fun ctrlNavMod(id: String): Modifier {
                val n = ctrlNeighbors[id]
                return Modifier.linearFocusOrder(
                    left = n?.left?.let(ctrlReqMap::get),
                    right = n?.right?.let(ctrlReqMap::get),
                    up = timelineFocus,
                    down = FocusRequester.Cancel,
                )
            }

            val progressFraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

            fun seekToFraction(fraction: Float) {
                val total = exoPlayer.duration.takeIf { it > 0 } ?: durationMs
                if (total <= 0L) return
                val targetMs = AdaptiveLayoutLogic.scrubFractionToPositionMs(fraction, total)
                exoPlayer.seekTo(targetMs)
                positionMs = targetMs
                bumpHud()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blockFocusWhen(activeDrawer != null)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xD908090C), Color.Transparent, Color(0xE608090C)),
                        ),
                    )
                    .then(
                        if (layout.isTv) {
                            Modifier.padding(horizontal = TvDimens.SafeHorizontal, vertical = TvDimens.SafeVertical)
                        } else {
                            Modifier
                                .systemBarsPadding()
                                .displayCutoutPadding()
                                .padding(
                                    horizontal = layout.horizontalPaddingDp.dp,
                                    vertical = layout.verticalSafePaddingDp.dp,
                                )
                        },
                    ),
            ) {
                if (layout.isTv) {
                // HUD Top Row (TV)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        TvPillButton(
                            text = "←  Назад",
                            onClick = onClose,
                            compact = true,
                            focusRequester = backBtnFocus,
                            modifier = Modifier.linearFocusOrder(
                                left = null,
                                right = null,
                                up = FocusRequester.Cancel,
                                down = timelineFocus,
                            ),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (metaText.isNotBlank()) {
                                Text(text = metaText, color = TvColors.TextSecondary, fontSize = 12.sp, maxLines = 1)
                            }
                            Text(
                                text = currentMedia?.title.orEmpty(),
                                color = TvColors.TextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudBadge(langName)
                        HudBadge(qualityBadge, accent = true)
                        if (hasSubtitles && subtitlesEnabled) {
                            HudBadge("CC")
                        }
                    }
                }

                // HUD Bottom Controls (TV)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Timeline row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = formatDuration(positionMs / 1000.0),
                            color = TvColors.TextPrimary,
                            fontSize = 13.sp,
                        )
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .height(22.dp)
                                .focusRequester(timelineFocus)
                                .linearFocusOrder(
                                    left = null,
                                    right = null,
                                    up = backBtnFocus,
                                    down = playPauseFocus,
                                )
                                .onFocusChanged { timelineFocused = it.isFocused }
                                .clip(RoundedCornerShape(999.dp))
                                .border(
                                    width = if (timelineFocused) 2.dp else 0.dp,
                                    color = if (timelineFocused) TvColors.FocusRing else Color.Transparent,
                                    shape = RoundedCornerShape(999.dp),
                                )
                                .pointerInput(durationMs) {
                                    detectTapGestures { offset ->
                                        if (size.width > 0) {
                                            seekToFraction(offset.x / size.width.toFloat())
                                        }
                                    }
                                }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0x33FFFFFF)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bufferedPct)
                                        .fillMaxHeight()
                                        .background(Color(0x55FFFFFF)),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressFraction)
                                        .fillMaxHeight()
                                        .background(TvColors.Accent),
                                )
                            }
                        }
                        Text(
                            text = formatDuration(durationMs / 1000.0),
                            color = TvColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }

                    // Controls bar (TV)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerCtrlBtn(
                                icon = "⏮",
                                label = "Пред.",
                                enabled = prevEnabled,
                                focusRequester = ctrlReqMap["prev"],
                                modifier = ctrlNavMod("prev"),
                                onClick = { playPrevious() },
                            )
                            PlayerCtrlBtn(
                                icon = "↺",
                                label = "-5с",
                                focusRequester = ctrlReqMap["rew5"],
                                modifier = ctrlNavMod("rew5"),
                                onClick = { seekBySeconds(-5) },
                            )
                            PlayerCtrlBtn(
                                icon = if (isPlaying) "⏸" else "▶",
                                label = null,
                                primary = true,
                                focusRequester = playPauseFocus,
                                modifier = ctrlNavMod("playPause"),
                                onClick = { togglePlayPause() },
                            )
                            PlayerCtrlBtn(
                                icon = "↻",
                                label = "+15с",
                                focusRequester = ctrlReqMap["fwd15"],
                                modifier = ctrlNavMod("fwd15"),
                                onClick = { seekBySeconds(15) },
                            )
                            PlayerCtrlBtn(
                                icon = "⏭",
                                label = "След.",
                                enabled = nextEnabled,
                                focusRequester = ctrlReqMap["next"],
                                modifier = ctrlNavMod("next"),
                                onClick = { playNext() },
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerCtrlBtn(
                                icon = if (isMuted) "🔇" else "🔊",
                                label = if (isMuted) "Без зв." else "Звук",
                                focusRequester = ctrlReqMap["mute"],
                                modifier = ctrlNavMod("mute"),
                                onClick = { toggleMute() },
                            )
                            PlayerCtrlBtn(
                                icon = "CC",
                                label = if (!hasSubtitles) "Нет" else if (subtitlesEnabled) "Вкл" else "Выкл",
                                enabled = ccEnabled,
                                active = hasSubtitles && subtitlesEnabled,
                                focusRequester = ctrlReqMap["cc"],
                                modifier = ctrlNavMod("cc"),
                                onClick = {
                                    val next = !subtitlesEnabled
                                    onSubtitlesChanged(next)
                                    syncSubtitlesOnly(next)
                                    showToast(if (next) "Субтитры включены" else "Субтитры выключены")
                                    bumpHud()
                                },
                            )
                            PlayerCtrlBtn(
                                icon = "${playbackRate.formatRate()}×",
                                label = "Скорость",
                                focusRequester = ctrlReqMap["speed"],
                                modifier = ctrlNavMod("speed"),
                                onClick = {
                                    activeDrawer = PlayerDrawer.SPEED
                                    bumpHud()
                                },
                            )
                            PlayerCtrlBtn(
                                icon = "HD",
                                label = if (preferredQuality == "auto") "Авто · $qualityBadge" else qualityBadge,
                                focusRequester = ctrlReqMap["quality"],
                                modifier = ctrlNavMod("quality"),
                                onClick = {
                                    activeDrawer = PlayerDrawer.QUALITY
                                    bumpHud()
                                },
                            )
                            PlayerCtrlBtn(
                                icon = "🌐",
                                label = "Язык",
                                focusRequester = ctrlReqMap["language"],
                                modifier = ctrlNavMod("language"),
                                onClick = {
                                    activeDrawer = PlayerDrawer.LANGUAGE
                                    bumpHud()
                                },
                            )
                            PlayerCtrlBtn(
                                icon = "☰",
                                label = if (playlist.size > 1) "Список (${playlist.size})" else "Список",
                                enabled = playlistEnabled,
                                focusRequester = ctrlReqMap["playlist"],
                                modifier = ctrlNavMod("playlist"),
                                onClick = {
                                    activeDrawer = PlayerDrawer.PLAYLIST
                                    bumpHud()
                                },
                            )
                        }
                    }
                }
                } else {
                    // Mobile / Tablet Touch HUD
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            TvPillButton(
                                text = "←",
                                onClick = onClose,
                                compact = true,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                if (metaText.isNotBlank()) {
                                    Text(
                                        text = metaText,
                                        color = TvColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = currentMedia?.title.orEmpty(),
                                    color = TvColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(start = 8.dp),
                        ) {
                            HudBadge(qualityBadge, accent = true)
                            TvPillButton(
                                text = if (isLandscapeForced) "▯" else "⛶",
                                onClick = { toggleLandscape() },
                                compact = true,
                            )
                        }
                    }

                    // Center transport controls (touch-friendly)
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(if (layout.isCompact) 10.dp else 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerCtrlBtn(
                            icon = "⏮",
                            label = null,
                            enabled = prevEnabled,
                            onClick = { playPrevious() },
                        )
                        PlayerCtrlBtn(
                            icon = "↺",
                            label = "-5с",
                            onClick = { seekBySeconds(-5) },
                        )
                        PlayerCtrlBtn(
                            icon = if (isPlaying) "⏸" else "▶",
                            label = null,
                            primary = true,
                            onClick = { togglePlayPause() },
                        )
                        PlayerCtrlBtn(
                            icon = "↻",
                            label = "+15с",
                            onClick = { seekBySeconds(15) },
                        )
                        PlayerCtrlBtn(
                            icon = "⏭",
                            label = null,
                            enabled = nextEnabled,
                            onClick = { playNext() },
                        )
                    }

                    // Bottom timeline + scrollable utility controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = formatDuration(positionMs / 1000.0),
                                color = TvColors.TextPrimary,
                                fontSize = 12.sp,
                            )
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .pointerInput(durationMs) {
                                        detectTapGestures { offset ->
                                            if (size.width > 0) {
                                                seekToFraction(offset.x / size.width.toFloat())
                                            }
                                        }
                                    }
                                    .pointerInput(durationMs) {
                                        detectHorizontalDragGestures { change, _ ->
                                            change.consume()
                                            if (size.width > 0) {
                                                seekToFraction(change.position.x / size.width.toFloat())
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                val trackWidth = maxWidth
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0x33FFFFFF)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(bufferedPct)
                                            .fillMaxHeight()
                                            .background(Color(0x55FFFFFF)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(progressFraction)
                                            .fillMaxHeight()
                                            .background(TvColors.Accent),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .offset(x = (trackWidth * progressFraction - 7.dp).coerceAtLeast(0.dp))
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(TvColors.Accent),
                                )
                            }
                            Text(
                                text = formatDuration(durationMs / 1000.0),
                                color = TvColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerCtrlBtn(
                                icon = if (isMuted) "🔇" else "🔊",
                                label = if (isMuted) "Без зв." else "Звук",
                                onClick = { toggleMute() },
                            )
                            PlayerCtrlBtn(
                                icon = "CC",
                                label = if (!hasSubtitles) "Нет" else if (subtitlesEnabled) "Вкл" else "Выкл",
                                enabled = ccEnabled,
                                active = hasSubtitles && subtitlesEnabled,
                                onClick = {
                                    val next = !subtitlesEnabled
                                    onSubtitlesChanged(next)
                                    syncSubtitlesOnly(next)
                                    showToast(if (next) "Субтитры включены" else "Субтитры выключены")
                                    bumpHud()
                                },
                            )
                            PlayerCtrlBtn(
                                icon = "${playbackRate.formatRate()}×",
                                label = "Скорость",
                                onClick = {
                                    activeDrawer = PlayerDrawer.SPEED
                                    bumpHud()
                                },
                            )
                            PlayerCtrlBtn(
                                icon = "HD",
                                label = if (preferredQuality == "auto") "Авто · $qualityBadge" else qualityBadge,
                                onClick = {
                                    activeDrawer = PlayerDrawer.QUALITY
                                    bumpHud()
                                },
                            )
                            PlayerCtrlBtn(
                                icon = "🌐",
                                label = langName,
                                onClick = {
                                    activeDrawer = PlayerDrawer.LANGUAGE
                                    bumpHud()
                                },
                            )
                            PlayerCtrlBtn(
                                icon = "☰",
                                label = if (playlist.size > 1) "Список (${playlist.size})" else "Список",
                                enabled = playlistEnabled,
                                onClick = {
                                    activeDrawer = PlayerDrawer.PLAYLIST
                                    bumpHud()
                                },
                            )
                        }
                    }
                }
            }
        }

        // Side drawer / Mobile bottom sheet (Quality / Speed / Language / Playlist)
        if (activeDrawer != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { activeDrawer = null },
                    ),
            ) {
                val drawerShape = if (layout.isCompact) {
                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                } else {
                    RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
                }
                val drawerModifier = if (layout.isCompact) {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.62f)
                        .clip(drawerShape)
                        .background(TvColors.BgElevated)
                        .border(1.dp, TvColors.BorderStrong, drawerShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .navigationBarsPadding()
                        .padding(18.dp)
                        .focusGroup()
                } else {
                    val widthMod = if (layout.isTv) {
                        Modifier.width(420.dp)
                    } else {
                        Modifier
                            .fillMaxWidth(0.58f)
                            .widthIn(max = 420.dp)
                    }
                    Modifier
                        .align(Alignment.CenterEnd)
                        .then(widthMod)
                        .fillMaxHeight()
                        .clip(drawerShape)
                        .background(TvColors.BgElevated)
                        .border(1.dp, TvColors.BorderStrong, drawerShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(24.dp)
                        .focusGroup()
                }
                Column(
                    modifier = drawerModifier,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val drawerTitle = when (activeDrawer!!) {
                        PlayerDrawer.QUALITY -> "Качество видео"
                        PlayerDrawer.SPEED -> "Скорость воспроизведения"
                        PlayerDrawer.LANGUAGE -> "Язык этого видео"
                        PlayerDrawer.PLAYLIST -> "Очередь (${playlist.size})"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = drawerTitle,
                            color = TvColors.TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TvPillButton(
                            text = "✕",
                            compact = true,
                            onClick = { activeDrawer = null },
                        )
                    }

                    when (activeDrawer!!) {
                        PlayerDrawer.QUALITY -> {
                            val topLabel = streams.firstOrNull()?.label ?: "HD"
                            val hasSelectedStream = streams.any { (it.label ?: "${it.frameHeight ?: 0}p") == preferredQuality }
                            val autoGetsFocus = preferredQuality == "auto" || !hasSelectedStream
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "auto") {
                                    val isSel = preferredQuality == "auto"
                                    ModalSelectableRow(
                                        title = "Автоматически",
                                        subtitle = "Максимум ($topLabel)",
                                        selected = isSel,
                                        focusRequester = if (autoGetsFocus) drawerFocus else null,
                                        onClick = {
                                            onQualityChanged("auto")
                                            val next = pickStreamByQuality(streams, "auto")
                                            if (next != null && next.progressiveDownloadURL != activeStream?.progressiveDownloadURL) {
                                                activeStream = next
                                                loadPlaylistItem(
                                                    currentIndex,
                                                    resumeTimeMs = exoPlayer.currentPosition,
                                                    shouldPlay = exoPlayer.isPlaying,
                                                )
                                                showToast("Качество: ${next.label}")
                                            }
                                            activeDrawer = null
                                        },
                                    )
                                }
                                itemsIndexed(streams, key = { idx, s -> "${s.label}_$idx" }) { _, stream ->
                                    val lbl = stream.label ?: "${stream.frameHeight ?: 0}p"
                                    val isSel = preferredQuality == lbl
                                    val sub = buildString {
                                        if (stream.frameWidth != null && stream.frameHeight != null) {
                                            append("${stream.frameWidth}×${stream.frameHeight}")
                                        }
                                        if (stream.bitRate != null) {
                                            if (isNotEmpty()) append(" · ")
                                            append("${stream.bitRate.toInt()} кбит/с")
                                        }
                                    }
                                    ModalSelectableRow(
                                        title = lbl,
                                        subtitle = sub,
                                        selected = isSel,
                                        focusRequester = if (isSel) drawerFocus else null,
                                        onClick = {
                                            onQualityChanged(lbl)
                                            if (stream.progressiveDownloadURL != activeStream?.progressiveDownloadURL) {
                                                activeStream = stream
                                                loadPlaylistItem(
                                                    currentIndex,
                                                    resumeTimeMs = exoPlayer.currentPosition,
                                                    shouldPlay = exoPlayer.isPlaying,
                                                )
                                                showToast("Качество: $lbl")
                                            }
                                            activeDrawer = null
                                        },
                                    )
                                }
                            }
                        }

                        PlayerDrawer.SPEED -> {
                            val selectedSpeedIdx = PlayerLogic.SPEEDS.indexOfFirst { it == playbackRate }.coerceAtLeast(0)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(PlayerLogic.SPEEDS) { idx, spd ->
                                    val isSel = playbackRate == spd
                                    ModalSelectableRow(
                                        title = if (spd == 1.0f) "1× · Обычная" else "${spd.formatRate()}×",
                                        subtitle = "",
                                        selected = isSel,
                                        focusRequester = if (idx == selectedSpeedIdx) drawerFocus else null,
                                        onClick = {
                                            playbackRate = spd
                                            exoPlayer.setPlaybackSpeed(spd)
                                            showToast("Скорость: ${spd.formatRate()}×")
                                            activeDrawer = null
                                        },
                                    )
                                }
                            }
                        }

                        PlayerDrawer.LANGUAGE -> {
                            val availCodes = currentMedia?.availableLanguages?.toSet() ?: setOf(currentLangCode)
                            val filtered = languages.filter { availCodes.contains(it.code) }
                            val ordered = sortLanguagesWithPopular(filtered).all.ifEmpty {
                                listOf(LanguageItem(code = currentLangCode, vernacular = currentLangCode))
                            }
                            val selectedLangIdx = ordered.indexOfFirst { it.code == currentLangCode }.coerceAtLeast(0)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(ordered, key = { _, l -> l.code }) { idx, lang ->
                                    val isSel = lang.code == currentLangCode
                                    ModalSelectableRow(
                                        title = lang.displayName(),
                                        subtitle = lang.subtitleName(),
                                        selected = isSel,
                                        focusRequester = if (idx == selectedLangIdx) drawerFocus else null,
                                        onClick = {
                                            if (lang.code != currentLangCode) {
                                                val pos = exoPlayer.currentPosition
                                                val wasPlaying = exoPlayer.isPlaying
                                                activeDrawer = null
                                                showToast("Язык: ${lang.displayName()}")
                                                loadPlaylistItem(
                                                    index = currentIndex,
                                                    langOverride = lang.code,
                                                    resumeTimeMs = pos,
                                                    shouldPlay = wasPlaying,
                                                )
                                            } else {
                                                activeDrawer = null
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        PlayerDrawer.PLAYLIST -> {
                            val selectedTrackIdx = currentIndex.coerceIn(0, playlist.lastIndex)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(playlist) { idx, item ->
                                    val isCurrent = idx == currentIndex
                                    val dur = item.durationFormattedHHMM?.takeIf { it.isNotBlank() }
                                        ?: formatDuration(item.duration)
                                    val thumb = getBestImage(item.images, preferHero = false)
                                    PlaylistDrawerItem(
                                        title = item.title ?: "Видео",
                                        duration = dur,
                                        thumbUrl = thumb,
                                        imageLoader = imageLoader,
                                        selected = isCurrent,
                                        focusRequester = if (idx == selectedTrackIdx) drawerFocus else null,
                                        onClick = {
                                            activeDrawer = null
                                            if (idx != currentIndex) {
                                                loadPlaylistItem(idx)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudBadge(text: String, accent: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (accent) TvColors.Accent else Color(0x28FFFFFF))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = if (accent) TvColors.AccentInk else TvColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PlayerCtrlBtn(
    icon: String,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    active: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = if (primary) CircleShape else RoundedCornerShape(12.dp)
    val bg = when {
        !enabled -> Color(0x10FFFFFF)
        isFocused -> TvColors.Accent
        primary -> Color(0xFFD6DCE7)
        active -> Color(0x33FFFFFF)
        else -> Color(0x18FFFFFF)
    }
    val fg = when {
        !enabled -> TvColors.TextMuted
        isFocused || primary -> TvColors.AccentInk
        else -> TvColors.TextPrimary
    }

    Column(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(bg)
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) TvColors.FocusRing else Color(0x1FFFFFFF),
                shape = shape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(
                horizontal = if (primary) 18.dp else 12.dp,
                vertical = if (primary) 13.dp else 8.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = icon,
            color = fg,
            fontSize = if (primary) 18.sp else 14.sp,
            fontWeight = FontWeight.Bold,
        )
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = fg,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlaylistDrawerItem(
    title: String,
    duration: String,
    thumbUrl: String?,
    imageLoader: ImageLoader,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(if (isFocused) TvColors.BgSurface else if (selected) Color(0x1CFFFFFF) else TvColors.BgCard)
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) TvColors.FocusRing else TvColors.Border,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NetworkImage(
            url = thumbUrl,
            imageLoader = imageLoader,
            maxWidthPx = 240,
            modifier = Modifier
                .width(88.dp)
                .height(50.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                color = TvColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = duration, color = TvColors.TextSecondary, fontSize = 11.sp)
        }
        if (selected) {
            Text(text = "▶", color = TvColors.Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun Float.formatRate(): String {
    return if (this % 1.0f == 0.0f) toInt().toString() else toString()
}
