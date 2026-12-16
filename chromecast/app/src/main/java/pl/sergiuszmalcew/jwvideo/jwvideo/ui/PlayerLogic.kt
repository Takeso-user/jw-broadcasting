package pl.sergiuszmalcew.jwvideo.ui

import pl.sergiuszmalcew.jwvideo.data.MediaFile
import pl.sergiuszmalcew.jwvideo.data.MediaItem
import pl.sergiuszmalcew.jwvideo.data.SubtitleCue
import pl.sergiuszmalcew.jwvideo.data.pickStreamByQuality

enum class PlayerDrawer {
    QUALITY,
    SPEED,
    LANGUAGE,
    PLAYLIST,
}

enum class PlayerBackOutcome {
    CLOSE_DRAWER,
    HIDE_HUD,
    EXIT_PLAYER,
}

object PlayerLogic {
    val SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    fun resolveBackOutcome(
        activeDrawer: PlayerDrawer?,
        hudVisible: Boolean,
        hasError: Boolean,
    ): PlayerBackOutcome {
        return when {
            activeDrawer != null -> PlayerBackOutcome.CLOSE_DRAWER
            hudVisible && !hasError -> PlayerBackOutcome.HIDE_HUD
            else -> PlayerBackOutcome.EXIT_PLAYER
        }
    }

    fun clampSeekPositionMs(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        return (currentMs + deltaMs).coerceIn(0L, durationMs)
    }

    fun resolvePreviousAction(currentPositionMs: Long, currentIndex: Int): Int? {
        return when {
            currentPositionMs > 5_000L -> currentIndex // Restart current video
            currentIndex > 0 -> currentIndex - 1
            else -> null
        }
    }

    fun resolveNextIndex(currentIndex: Int, playlistSize: Int): Int? {
        return if (currentIndex + 1 < playlistSize) currentIndex + 1 else null
    }

    fun activeSubtitleText(cues: List<SubtitleCue>, positionMs: Long): String? {
        if (cues.isEmpty()) return null
        val matching = cues.filter { positionMs in it.startMs..it.endMs }
        if (matching.isEmpty()) return null
        return matching.joinToString("\n") { it.text }
    }

    fun pickQualityStream(streams: List<MediaFile>, qualityPref: String): MediaFile? {
        return pickStreamByQuality(streams, qualityPref)
    }

    fun shufflePlaylist(items: List<MediaItem>): List<MediaItem> {
        return items.shuffled()
    }
}
