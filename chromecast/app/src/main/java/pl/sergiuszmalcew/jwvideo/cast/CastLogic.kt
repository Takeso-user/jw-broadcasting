package pl.sergiuszmalcew.jwvideo.cast

data class CastState(
    val isAvailable: Boolean = false,
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val deviceName: String? = null,
    val remoteIsPlaying: Boolean = false,
    val remotePositionMs: Long = 0L,
    val remoteDurationMs: Long = 0L,
    val remoteMediaUrl: String? = null,
)

object CastLogic {
    const val MIN_CAST_PLAYBACK_RATE = 0.5
    const val MAX_CAST_PLAYBACK_RATE = 2.0

    fun resolveMimeType(streamUrl: String): String {
        val clean = streamUrl.substringBefore('?').substringBefore('#').lowercase()
        return when {
            clean.endsWith(".m3u8") -> "application/x-mpegURL"
            clean.endsWith(".webm") -> "video/webm"
            else -> "video/mp4"
        }
    }

    fun clampCastPlaybackRate(rate: Float): Double {
        return rate.toDouble().coerceIn(MIN_CAST_PLAYBACK_RATE, MAX_CAST_PLAYBACK_RATE)
    }

    fun shouldShowCastUi(isTv: Boolean, isCastAvailable: Boolean): Boolean {
        return !isTv && isCastAvailable
    }

    fun buildCastingStatusText(deviceName: String?): String {
        val trimmed = deviceName?.trim()
        return if (!trimmed.isNullOrEmpty()) "Трансляция на $trimmed" else "Трансляция на ТВ"
    }
}
