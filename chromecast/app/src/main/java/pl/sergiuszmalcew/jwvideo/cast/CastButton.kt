package pl.sergiuszmalcew.jwvideo.cast

import android.view.ContextThemeWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import pl.sergiuszmalcew.jwvideo.ui.TvColors
import pl.sergiuszmalcew.jwvideo.ui.TvDimens

@Composable
fun CastRouteButton(
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(TvDimens.PillCorner)
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(shape)
            .background(Color(0x1FFFFFFF))
            .border(1.dp, TvColors.BorderStrong, shape)
            .testTag("cast_route_button"),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                val themed = ContextThemeWrapper(
                    ctx,
                    androidx.appcompat.R.style.Theme_AppCompat_NoActionBar,
                )
                MediaRouteButton(themed).apply {
                    setAlwaysVisible(true)
                    runCatching {
                        CastButtonFactory.setUpMediaRouteButton(themed, this)
                    }
                }
            },
            modifier = Modifier.size(32.dp),
        )
    }
}
