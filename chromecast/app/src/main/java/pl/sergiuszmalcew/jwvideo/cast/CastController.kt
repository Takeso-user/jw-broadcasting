package pl.sergiuszmalcew.jwvideo.cast

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class CastController(context: Context, isTv: Boolean) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(CastState())
    val state: StateFlow<CastState> = _state.asStateFlow()

    var onRemoteMediaFinished: (() -> Unit)? = null

    private var castContext: CastContext? = null
    private var attachedClient: RemoteMediaClient? = null
    private var lastIdleReason: Int = MediaStatus.IDLE_REASON_NONE
    private var lastPlayerState: Int = MediaStatus.PLAYER_STATE_UNKNOWN

    private val mediaCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            val client = attachedClient ?: return
            val status = client.mediaStatus
            val playerState = status?.playerState ?: MediaStatus.PLAYER_STATE_UNKNOWN
            val idleReason = status?.idleReason ?: MediaStatus.IDLE_REASON_NONE

            val finishedNow = playerState == MediaStatus.PLAYER_STATE_IDLE &&
                idleReason == MediaStatus.IDLE_REASON_FINISHED &&
                (lastPlayerState != MediaStatus.PLAYER_STATE_IDLE || lastIdleReason != MediaStatus.IDLE_REASON_FINISHED)
            lastPlayerState = playerState
            lastIdleReason = idleReason

            _state.update {
                it.copy(
                    remoteIsPlaying = client.isPlaying,
                    remotePositionMs = client.approximateStreamPosition.coerceAtLeast(0L),
                    remoteDurationMs = client.streamDuration.coerceAtLeast(0L),
                )
            }

            if (finishedNow) {
                onRemoteMediaFinished?.invoke()
            }
        }
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            _state.update { it.copy(isConnecting = true) }
        }

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            attachSession(session)
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            detachSession()
        }

        override fun onSessionEnding(session: CastSession) = Unit

        override fun onSessionEnded(session: CastSession, error: Int) {
            detachSession()
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) {
            _state.update { it.copy(isConnecting = true) }
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            attachSession(session)
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            detachSession()
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) {
            detachSession()
        }
    }

    init {
        if (!isTv) {
            runCatching {
                CastContext.getSharedInstance(
                    appContext,
                    ContextCompat.getMainExecutor(appContext),
                ).addOnSuccessListener { ctx ->
                    castContext = ctx
                    runCatching {
                        ctx.sessionManager.addSessionManagerListener(
                            sessionListener,
                            CastSession::class.java,
                        )
                    }
                    _state.update { it.copy(isAvailable = true) }
                    ctx.sessionManager.currentCastSession?.takeIf { it.isConnected }?.let { active ->
                        attachSession(active)
                    }
                }.addOnFailureListener { err ->
                    Log.w(TAG, "Google Cast unavailable on this device", err)
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed to initialize Google Cast", err)
            }
        }
    }

    private fun attachSession(session: CastSession) {
        detachMediaCallback()
        val client = session.remoteMediaClient
        attachedClient = client
        lastIdleReason = MediaStatus.IDLE_REASON_NONE
        lastPlayerState = MediaStatus.PLAYER_STATE_UNKNOWN
        client?.registerCallback(mediaCallback)
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = true,
                deviceName = session.castDevice?.friendlyName,
                remoteIsPlaying = client?.isPlaying == true,
                remotePositionMs = client?.approximateStreamPosition?.coerceAtLeast(0L) ?: 0L,
                remoteDurationMs = client?.streamDuration?.coerceAtLeast(0L) ?: 0L,
            )
        }
    }

    private fun detachMediaCallback() {
        runCatching { attachedClient?.unregisterCallback(mediaCallback) }
        attachedClient = null
        lastIdleReason = MediaStatus.IDLE_REASON_NONE
        lastPlayerState = MediaStatus.PLAYER_STATE_UNKNOWN
    }

    private fun detachSession() {
        detachMediaCallback()
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                deviceName = null,
                remoteIsPlaying = false,
                remoteMediaUrl = null,
            )
        }
    }

    private fun activeClient(): RemoteMediaClient? {
        return attachedClient
            ?: castContext?.sessionManager?.currentCastSession?.takeIf { it.isConnected }?.remoteMediaClient
    }

    fun castVideo(
        title: String,
        subtitle: String?,
        streamUrl: String,
        imageUrl: String?,
        subtitleVttUrl: String?,
        subtitlesEnabled: Boolean,
        startPositionMs: Long,
        autoPlay: Boolean,
        playbackRate: Float,
    ): Boolean {
        val client = activeClient() ?: return false
        return runCatching {
            val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
                putString(MediaMetadata.KEY_TITLE, title)
                if (!subtitle.isNullOrBlank()) {
                    putString(MediaMetadata.KEY_SUBTITLE, subtitle)
                }
                if (!imageUrl.isNullOrBlank()) {
                    addImage(WebImage(Uri.parse(imageUrl)))
                }
            }

            val mediaInfoBuilder = MediaInfo.Builder(streamUrl)
                .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                .setContentType(CastLogic.resolveMimeType(streamUrl))
                .setMetadata(metadata)

            val hasSubtitles = !subtitleVttUrl.isNullOrBlank()
            if (hasSubtitles) {
                val track = MediaTrack.Builder(SUBTITLE_TRACK_ID, MediaTrack.TYPE_TEXT)
                    .setName("Subtitles")
                    .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                    .setContentId(subtitleVttUrl)
                    .setContentType("text/vtt")
                    .build()
                mediaInfoBuilder.setMediaTracks(listOf(track))
            }

            val clampedPos = startPositionMs.coerceAtLeast(0L)
            val request = MediaLoadRequestData.Builder()
                .setMediaInfo(mediaInfoBuilder.build())
                .setAutoplay(autoPlay)
                .setCurrentTime(clampedPos)
                .setPlaybackRate(CastLogic.clampCastPlaybackRate(playbackRate))
                .setActiveTrackIds(
                    if (subtitlesEnabled && hasSubtitles) longArrayOf(SUBTITLE_TRACK_ID) else longArrayOf(),
                )
                .build()

            client.load(request)
            _state.update {
                it.copy(
                    remoteMediaUrl = streamUrl,
                    remotePositionMs = clampedPos,
                    remoteIsPlaying = autoPlay,
                )
            }
            true
        }.getOrElse { err ->
            Log.e(TAG, "Failed to load media on Cast device", err)
            false
        }
    }

    fun togglePlayPause(): Boolean {
        val client = activeClient() ?: return false
        return runCatching {
            val willPlay = !client.isPlaying
            if (willPlay) client.play() else client.pause()
            _state.update { it.copy(remoteIsPlaying = willPlay) }
            willPlay
        }.getOrDefault(false)
    }

    fun play() {
        runCatching {
            activeClient()?.play()
            _state.update { it.copy(remoteIsPlaying = true) }
        }
    }

    fun pause() {
        runCatching {
            activeClient()?.pause()
            _state.update { it.copy(remoteIsPlaying = false) }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        runCatching {
            activeClient()?.seek(MediaSeekOptions.Builder().setPosition(clamped).build())
            _state.update { it.copy(remotePositionMs = clamped) }
        }
    }

    fun setPlaybackRate(rate: Float) {
        runCatching {
            activeClient()?.setPlaybackRate(CastLogic.clampCastPlaybackRate(rate))
        }
    }

    fun setMuted(muted: Boolean) {
        runCatching {
            activeClient()?.setStreamMute(muted)
        }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        runCatching {
            val ids = if (enabled) longArrayOf(SUBTITLE_TRACK_ID) else longArrayOf()
            activeClient()?.setActiveMediaTracks(ids)
        }
    }

    fun pollProgress() {
        val client = activeClient() ?: return
        runCatching {
            _state.update {
                it.copy(
                    remoteIsPlaying = client.isPlaying,
                    remotePositionMs = client.approximateStreamPosition.coerceAtLeast(0L),
                    remoteDurationMs = client.streamDuration.coerceAtLeast(0L),
                )
            }
        }
    }

    fun release() {
        detachMediaCallback()
        runCatching {
            castContext?.sessionManager?.removeSessionManagerListener(
                sessionListener,
                CastSession::class.java,
            )
        }
        onRemoteMediaFinished = null
    }

    companion object {
        private const val TAG = "JWVideoCast"
        private const val SUBTITLE_TRACK_ID = 1L
    }
}
