package pl.sergiuszmalcew.jwvideo.ui

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.compositionLocalOf

enum class DeviceFormFactor {
    TV,
    COMPACT,
    MEDIUM,
}

data class AppLayoutSpec(
    val formFactor: DeviceFormFactor,
    val screenWidthDp: Int,
) {
    val isTv: Boolean get() = formFactor == DeviceFormFactor.TV
    val isCompact: Boolean get() = formFactor == DeviceFormFactor.COMPACT
    val isTouchDevice: Boolean get() = !isTv

    val horizontalPaddingDp: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 48
            DeviceFormFactor.MEDIUM -> 24
            DeviceFormFactor.COMPACT -> 16
        }

    val verticalSafePaddingDp: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 27
            DeviceFormFactor.MEDIUM -> 16
            DeviceFormFactor.COMPACT -> 12
        }

    val gridColumns: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 4
            DeviceFormFactor.MEDIUM -> if (screenWidthDp >= 840) 4 else 3
            DeviceFormFactor.COMPACT -> 2
        }

    val videoRailCardWidthDp: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 236
            DeviceFormFactor.MEDIUM -> 210
            DeviceFormFactor.COMPACT -> 184
        }

    val seeAllCardWidthDp: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 200
            DeviceFormFactor.MEDIUM -> 170
            DeviceFormFactor.COMPACT -> 148
        }

    val seeAllCardHeightDp: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 192
            DeviceFormFactor.MEDIUM -> 176
            DeviceFormFactor.COMPACT -> 162
        }

    val heroBannerHeightDp: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 330
            DeviceFormFactor.MEDIUM -> 250
            DeviceFormFactor.COMPACT -> 236
        }

    val heroCompactBannerHeightDp: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 250
            DeviceFormFactor.MEDIUM -> 206
            DeviceFormFactor.COMPACT -> 196
        }

    val heroContentWidthFraction: Float
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 0.70f
            DeviceFormFactor.MEDIUM -> 0.80f
            DeviceFormFactor.COMPACT -> 1.0f
        }

    val useBottomNavBar: Boolean
        get() = formFactor == DeviceFormFactor.COMPACT
}

object AdaptiveLayoutLogic {
    const val COMPACT_WIDTH_BREAKPOINT_DP = 600

    fun resolveFormFactor(isTelevision: Boolean, widthDp: Int): DeviceFormFactor {
        return when {
            isTelevision -> DeviceFormFactor.TV
            widthDp < COMPACT_WIDTH_BREAKPOINT_DP -> DeviceFormFactor.COMPACT
            else -> DeviceFormFactor.MEDIUM
        }
    }

    fun specFor(isTelevision: Boolean, widthDp: Int): AppLayoutSpec {
        val safeWidth = widthDp.coerceAtLeast(320)
        return AppLayoutSpec(
            formFactor = resolveFormFactor(isTelevision, safeWidth),
            screenWidthDp = safeWidth,
        )
    }

    fun shouldFitVideoWidth(
        containerWidth: Float,
        containerHeight: Float,
        videoAspectRatio: Float,
    ): Boolean {
        if (containerHeight <= 0f || videoAspectRatio <= 0f) return false
        return (containerWidth / containerHeight) < videoAspectRatio
    }

    fun scrubFractionToPositionMs(fraction: Float, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        return (fraction.coerceIn(0f, 1f) * durationMs).toLong()
    }
}

fun isTelevisionDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTvMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    return isTvMode || hasLeanback
}

val LocalAppLayout = compositionLocalOf {
    AdaptiveLayoutLogic.specFor(isTelevision = true, widthDp = 960)
}
