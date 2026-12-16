package pl.sergiuszmalcew.jwvideo

import pl.sergiuszmalcew.jwvideo.data.SubtitleCue
import pl.sergiuszmalcew.jwvideo.ui.PlayerBackOutcome
import pl.sergiuszmalcew.jwvideo.ui.PlayerDrawer
import pl.sergiuszmalcew.jwvideo.ui.PlayerLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerLogicTest {

    @Test
    fun resolveBackOutcome_followsThreeStepOrder() {
        assertEquals(
            PlayerBackOutcome.CLOSE_DRAWER,
            PlayerLogic.resolveBackOutcome(PlayerDrawer.QUALITY, hudVisible = true, hasError = false),
        )
        assertEquals(
            PlayerBackOutcome.HIDE_HUD,
            PlayerLogic.resolveBackOutcome(activeDrawer = null, hudVisible = true, hasError = false),
        )
        assertEquals(
            PlayerBackOutcome.EXIT_PLAYER,
            PlayerLogic.resolveBackOutcome(activeDrawer = null, hudVisible = false, hasError = false),
        )
        assertEquals(
            PlayerBackOutcome.EXIT_PLAYER,
            PlayerLogic.resolveBackOutcome(activeDrawer = null, hudVisible = true, hasError = true),
        )
    }

    @Test
    fun clampSeekPositionMs_staysWithinBounds() {
        assertEquals(0L, PlayerLogic.clampSeekPositionMs(3_000L, -5_000L, 60_000L))
        assertEquals(60_000L, PlayerLogic.clampSeekPositionMs(55_000L, 15_000L, 60_000L))
        assertEquals(25_000L, PlayerLogic.clampSeekPositionMs(10_000L, 15_000L, 60_000L))
    }

    @Test
    fun resolvePreviousAndNextIndex_handleBoundaries() {
        assertEquals(2, PlayerLogic.resolvePreviousAction(8_000L, 2)) // restart current
        assertEquals(1, PlayerLogic.resolvePreviousAction(2_000L, 2)) // go to previous
        assertNull(PlayerLogic.resolvePreviousAction(1_000L, 0))

        assertEquals(1, PlayerLogic.resolveNextIndex(0, 3))
        assertNull(PlayerLogic.resolveNextIndex(2, 3))
    }

    @Test
    fun activeSubtitleText_matchesCurrentPlaybackWindow() {
        val cues = listOf(
            SubtitleCue(1000L, 3000L, "First"),
            SubtitleCue(4000L, 6000L, "Second"),
        )
        assertNull(PlayerLogic.activeSubtitleText(cues, 500L))
        assertEquals("First", PlayerLogic.activeSubtitleText(cues, 2000L))
        assertNull(PlayerLogic.activeSubtitleText(cues, 3500L))
        assertEquals("Second", PlayerLogic.activeSubtitleText(cues, 5000L))
    }
}
