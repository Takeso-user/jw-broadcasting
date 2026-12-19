package pl.sergiuszmalcew.jwvideo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.sergiuszmalcew.jwvideo.ui.AdaptiveLayoutLogic
import pl.sergiuszmalcew.jwvideo.ui.DeviceFormFactor

class AdaptiveLayoutTest {

    @Test
    fun resolveFormFactor_distinguishesTvCompactAndMedium() {
        assertEquals(DeviceFormFactor.TV, AdaptiveLayoutLogic.resolveFormFactor(isTelevision = true, widthDp = 360))
        assertEquals(DeviceFormFactor.TV, AdaptiveLayoutLogic.resolveFormFactor(isTelevision = true, widthDp = 960))
        assertEquals(DeviceFormFactor.COMPACT, AdaptiveLayoutLogic.resolveFormFactor(isTelevision = false, widthDp = 360))
        assertEquals(DeviceFormFactor.COMPACT, AdaptiveLayoutLogic.resolveFormFactor(isTelevision = false, widthDp = 599))
        assertEquals(DeviceFormFactor.MEDIUM, AdaptiveLayoutLogic.resolveFormFactor(isTelevision = false, widthDp = 600))
        assertEquals(DeviceFormFactor.MEDIUM, AdaptiveLayoutLogic.resolveFormFactor(isTelevision = false, widthDp = 915))
    }

    @Test
    fun specFor_tvPreservesExistingFourColumnTenFootMetrics() {
        val tv = AdaptiveLayoutLogic.specFor(isTelevision = true, widthDp = 960)
        assertTrue(tv.isTv)
        assertFalse(tv.isCompact)
        assertFalse(tv.isTouchDevice)
        assertFalse(tv.useBottomNavBar)
        assertEquals(48, tv.horizontalPaddingDp)
        assertEquals(27, tv.verticalSafePaddingDp)
        assertEquals(4, tv.gridColumns)
        assertEquals(236, tv.videoRailCardWidthDp)
        assertEquals(200, tv.seeAllCardWidthDp)
        assertEquals(192, tv.seeAllCardHeightDp)
        assertEquals(330, tv.heroBannerHeightDp)
        assertEquals(250, tv.heroCompactBannerHeightDp)
        assertEquals(0.70f, tv.heroContentWidthFraction, 0.001f)
    }

    @Test
    fun specFor_compactPortraitPhoneUsesBottomNavAndTwoColumns() {
        val phone = AdaptiveLayoutLogic.specFor(isTelevision = false, widthDp = 390)
        assertFalse(phone.isTv)
        assertTrue(phone.isCompact)
        assertTrue(phone.isTouchDevice)
        assertTrue(phone.useBottomNavBar)
        assertEquals(16, phone.horizontalPaddingDp)
        assertEquals(12, phone.verticalSafePaddingDp)
        assertEquals(2, phone.gridColumns)
        assertEquals(184, phone.videoRailCardWidthDp)
        assertEquals(1.0f, phone.heroContentWidthFraction, 0.001f)
    }

    @Test
    fun specFor_landscapePhoneAndTabletScaleColumnsWithoutBottomNav() {
        val landscapePhone = AdaptiveLayoutLogic.specFor(isTelevision = false, widthDp = 780)
        assertEquals(DeviceFormFactor.MEDIUM, landscapePhone.formFactor)
        assertFalse(landscapePhone.useBottomNavBar)
        assertEquals(24, landscapePhone.horizontalPaddingDp)
        assertEquals(3, landscapePhone.gridColumns)

        val tablet = AdaptiveLayoutLogic.specFor(isTelevision = false, widthDp = 960)
        assertEquals(DeviceFormFactor.MEDIUM, tablet.formFactor)
        assertFalse(tablet.useBottomNavBar)
        assertEquals(4, tablet.gridColumns)
    }

    @Test
    fun shouldFitVideoWidth_handlesPortraitAndLandscapeContainers() {
        // 16:9 video in portrait phone viewport -> fit width (no horizontal cropping)
        assertTrue(AdaptiveLayoutLogic.shouldFitVideoWidth(containerWidth = 390f, containerHeight = 844f, videoAspectRatio = 16f / 9f))
        // 16:9 video in taller-than-16:9 landscape tablet viewport -> fit width
        assertTrue(AdaptiveLayoutLogic.shouldFitVideoWidth(containerWidth = 1280f, containerHeight = 800f, videoAspectRatio = 16f / 9f))
        // 16:9 video in wide ultrawide phone landscape -> fit height
        assertFalse(AdaptiveLayoutLogic.shouldFitVideoWidth(containerWidth = 915f, containerHeight = 412f, videoAspectRatio = 16f / 9f))
        // Invalid container height -> safe false
        assertFalse(AdaptiveLayoutLogic.shouldFitVideoWidth(containerWidth = 400f, containerHeight = 0f, videoAspectRatio = 16f / 9f))
    }

    @Test
    fun scrubFractionToPositionMs_clampsAndHandlesZeroDuration() {
        assertEquals(0L, AdaptiveLayoutLogic.scrubFractionToPositionMs(0.5f, 0L))
        assertEquals(0L, AdaptiveLayoutLogic.scrubFractionToPositionMs(0.5f, -1000L))
        assertEquals(0L, AdaptiveLayoutLogic.scrubFractionToPositionMs(-0.25f, 120_000L))
        assertEquals(60_000L, AdaptiveLayoutLogic.scrubFractionToPositionMs(0.5f, 120_000L))
        assertEquals(120_000L, AdaptiveLayoutLogic.scrubFractionToPositionMs(1.5f, 120_000L))
    }
}
