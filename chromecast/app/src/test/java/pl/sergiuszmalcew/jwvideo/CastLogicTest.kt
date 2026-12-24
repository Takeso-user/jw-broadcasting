package pl.sergiuszmalcew.jwvideo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.sergiuszmalcew.jwvideo.cast.CastLogic

class CastLogicTest {

    @Test
    fun `resolveMimeType maps mp4 m3u8 and webm cleanly ignoring query strings`() {
        assertEquals(
            "video/mp4",
            CastLogic.resolveMimeType("https://cfp2.jw-cdn.org/a/video_720P.mp4?token=abc"),
        )
        assertEquals(
            "application/x-mpegURL",
            CastLogic.resolveMimeType("https://cfp2.jw-cdn.org/a/master.m3u8#t=10"),
        )
        assertEquals(
            "video/webm",
            CastLogic.resolveMimeType("https://example.org/stream.WEBM"),
        )
        assertEquals(
            "video/mp4",
            CastLogic.resolveMimeType("https://example.org/unknown"),
        )
    }

    @Test
    fun `clampCastPlaybackRate enforces Google Cast supported range`() {
        assertEquals(0.5, CastLogic.clampCastPlaybackRate(0.25f), 0.0001)
        assertEquals(0.75, CastLogic.clampCastPlaybackRate(0.75f), 0.0001)
        assertEquals(1.0, CastLogic.clampCastPlaybackRate(1.0f), 0.0001)
        assertEquals(2.0, CastLogic.clampCastPlaybackRate(2.0f), 0.0001)
        assertEquals(2.0, CastLogic.clampCastPlaybackRate(3.0f), 0.0001)
    }

    @Test
    fun `shouldShowCastUi hides Cast button on TV and when unavailable`() {
        assertFalse(CastLogic.shouldShowCastUi(isTv = true, isCastAvailable = true))
        assertFalse(CastLogic.shouldShowCastUi(isTv = true, isCastAvailable = false))
        assertFalse(CastLogic.shouldShowCastUi(isTv = false, isCastAvailable = false))
        assertTrue(CastLogic.shouldShowCastUi(isTv = false, isCastAvailable = true))
    }

    @Test
    fun `buildCastingStatusText includes device name when present`() {
        assertEquals("Трансляция на Salon", CastLogic.buildCastingStatusText("Salon"))
        assertEquals("Трансляция на Salon", CastLogic.buildCastingStatusText("  Salon  "))
        assertEquals("Трансляция на ТВ", CastLogic.buildCastingStatusText(null))
        assertEquals("Трансляция на ТВ", CastLogic.buildCastingStatusText("   "))
    }
}
