package pl.sergiuszmalcew.jwvideo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sergiuszmalcew.jwvideo.BuildConfig
import pl.sergiuszmalcew.jwvideo.cast.CastRouteButton
import pl.sergiuszmalcew.jwvideo.data.CategoryItem
import pl.sergiuszmalcew.jwvideo.data.ImageLoader
import pl.sergiuszmalcew.jwvideo.data.MediaItem
import pl.sergiuszmalcew.jwvideo.data.formatDuration
import pl.sergiuszmalcew.jwvideo.data.getBestImage

@Composable
fun NetworkImage(
    url: String?,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    maxWidthPx: Int = 640,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackTitle: String? = null,
) {
    var bitmap by remember(url, maxWidthPx) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(url, maxWidthPx) {
        bitmap = imageLoader.load(url, maxWidthPx)
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(TvColors.BgCard),
            contentAlignment = Alignment.Center,
        ) {
            if (!fallbackTitle.isNullOrBlank()) {
                Text(
                    text = fallbackTitle,
                    color = TvColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
fun TvPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(TvDimens.PillCorner)
    val bgColor = when {
        !enabled -> Color(0x14FFFFFF)
        isFocused -> TvColors.Accent
        primary -> Color(0xFFD0D7E3)
        else -> Color(0x1FFFFFFF)
    }
    val textColor = when {
        !enabled -> TvColors.TextMuted
        isFocused || primary -> TvColors.AccentInk
        else -> TvColors.TextPrimary
    }
    val border = if (isFocused) {
        BorderStroke(2.5.dp, TvColors.FocusRing)
    } else {
        BorderStroke(1.dp, if (primary) Color.Transparent else TvColors.BorderStrong)
    }

    Surface(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        shape = shape,
        color = bgColor,
        border = border,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = if (compact) 13.sp else 15.sp,
            fontWeight = if (primary || isFocused) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = if (compact) 14.dp else 20.dp,
                vertical = if (compact) 8.dp else 11.dp,
            ),
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvTopBar(
    canGoBack: Boolean,
    activeTab: String,
    qualityLabel: String,
    languageLabel: String,
    showCastButton: Boolean = false,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onLatest: () -> Unit,
    onCategories: () -> Unit,
    onQualityClick: () -> Unit,
    onLanguageClick: () -> Unit,
) {
    val layout = LocalAppLayout.current
    if (!layout.isTv) {
        val compact = layout.isCompact
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xF508090C))
                .statusBarsPadding()
                .displayCutoutPadding()
                .heightIn(min = 56.dp)
                .padding(horizontal = layout.horizontalPaddingDp.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (canGoBack) {
                    TvPillButton(
                        text = "←",
                        onClick = onBack,
                        compact = true,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 28.dp else 32.dp)
                            .clip(CircleShape)
                            .background(Color(0x17FFFFFF))
                            .border(1.dp, TvColors.BorderStrong, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.size(if (compact) 12.dp else 13.dp)) {
                            val path = Path().apply {
                                moveTo(size.width * 0.25f, size.height * 0.15f)
                                lineTo(size.width * 0.88f, size.height * 0.50f)
                                lineTo(size.width * 0.25f, size.height * 0.85f)
                                close()
                            }
                            drawPath(path = path, color = TvColors.TextPrimary)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "JW Video",
                            color = TvColors.TextPrimary,
                            fontSize = if (compact) 15.sp else 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            color = TvColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.testTag("app_version_label"),
                        )
                    }
                }

                if (!layout.useBottomNavBar) {
                    Spacer(modifier = Modifier.width(4.dp))
                    TvNavTab(
                        label = "Главная",
                        active = activeTab == "home",
                        compact = true,
                        onClick = onHome,
                    )
                    TvNavTab(
                        label = "Новые",
                        active = activeTab == "latest",
                        compact = true,
                        onClick = onLatest,
                    )
                    TvNavTab(
                        label = "Категории",
                        active = activeTab == "categories",
                        compact = true,
                        onClick = onCategories,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                modifier = Modifier.padding(start = 8.dp),
            ) {
                if (showCastButton) {
                    CastRouteButton()
                }
                TvChipButton(
                    prefix = "HD",
                    label = qualityLabel,
                    compact = true,
                    onClick = onQualityClick,
                )
                TvChipButton(
                    prefix = "🌐",
                    label = languageLabel,
                    compact = true,
                    maxLabelWidth = if (compact) 72.dp else 120.dp,
                    onClick = onLanguageClick,
                )
            }
        }
        return
    }

    val (reqMap, neighbors) = remember(canGoBack) {
        buildLinearFocusMap(
            listOf(
                "back" to canGoBack,
                "home" to true,
                "latest" to true,
                "categories" to true,
                "quality" to true,
                "language" to true,
            ),
        )
    }

    fun navMod(id: String): Modifier {
        val n = neighbors[id]
        return Modifier.linearFocusOrder(
            left = n?.left?.let(reqMap::get),
            right = n?.right?.let(reqMap::get),
            up = FocusRequester.Cancel,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TvDimens.TopBarHeight)
            .background(Color(0xF508090C))
            .padding(horizontal = TvDimens.SafeHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (canGoBack) {
                TvPillButton(
                    text = "←",
                    onClick = onBack,
                    compact = true,
                    focusRequester = reqMap["back"],
                    modifier = navMod("back"),
                )
            }

            // Neutral monochrome play-circle brand mark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(end = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x17FFFFFF))
                        .border(1.dp, TvColors.BorderStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val path = Path().apply {
                            moveTo(size.width * 0.25f, size.height * 0.15f)
                            lineTo(size.width * 0.88f, size.height * 0.50f)
                            lineTo(size.width * 0.25f, size.height * 0.85f)
                            close()
                        }
                        drawPath(path = path, color = TvColors.TextPrimary)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "JW Video",
                        color = TvColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.BUILD_DATE}",
                        color = TvColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.testTag("app_version_label"),
                    )
                }
            }

            TvNavTab(
                label = "Главная",
                active = activeTab == "home",
                onClick = onHome,
                focusRequester = reqMap["home"],
                modifier = navMod("home"),
            )
            TvNavTab(
                label = "Новые видео",
                active = activeTab == "latest",
                onClick = onLatest,
                focusRequester = reqMap["latest"],
                modifier = navMod("latest"),
            )
            TvNavTab(
                label = "Категории",
                active = activeTab == "categories",
                onClick = onCategories,
                focusRequester = reqMap["categories"],
                modifier = navMod("categories"),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvChipButton(
                prefix = "HD",
                label = qualityLabel,
                onClick = onQualityClick,
                focusRequester = reqMap["quality"],
                modifier = navMod("quality"),
            )
            TvChipButton(
                prefix = "🌐",
                label = languageLabel,
                onClick = onLanguageClick,
                focusRequester = reqMap["language"],
                modifier = navMod("language"),
            )
        }
    }
}

@Composable
fun MobileBottomBar(
    activeTab: String,
    onHome: () -> Unit,
    onLatest: () -> Unit,
    onCategories: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF508090C)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(TvColors.Border),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MobileBottomNavItem(
                icon = "⌂",
                label = "Главная",
                active = activeTab == "home",
                onClick = onHome,
                modifier = Modifier.weight(1f),
            )
            MobileBottomNavItem(
                icon = "★",
                label = "Новые",
                active = activeTab == "latest",
                onClick = onLatest,
                modifier = Modifier.weight(1f),
            )
            MobileBottomNavItem(
                icon = "▤",
                label = "Категории",
                active = activeTab == "categories",
                onClick = onCategories,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MobileBottomNavItem(
    icon: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    val bg = if (active) Color(0x1EFFFFFF) else Color.Transparent
    val fg = if (active) TvColors.TextPrimary else TvColors.TextMuted

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = icon,
            color = fg,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TvNavTab(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(TvDimens.PillCorner)
    val bg = when {
        isFocused -> TvColors.Accent
        active -> Color(0x22FFFFFF)
        else -> Color.Transparent
    }
    val textColor = if (isFocused) TvColors.AccentInk else TvColors.TextPrimary

    Box(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(bg)
            .then(
                if (isFocused) Modifier.border(2.dp, TvColors.FocusRing, shape) else Modifier,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(
                horizontal = if (compact) 11.dp else 16.dp,
                vertical = if (compact) 6.dp else 9.dp,
            ),
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = if (compact) 13.sp else 15.sp,
            fontWeight = if (active || isFocused) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun TvChipButton(
    prefix: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    maxLabelWidth: Dp = Dp.Unspecified,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(TvDimens.PillCorner)
    val bg = if (isFocused) TvColors.Accent else Color(0x14FFFFFF)
    val textColor = if (isFocused) TvColors.AccentInk else TvColors.TextPrimary

    Row(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(bg)
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) TvColors.FocusRing else TvColors.BorderStrong,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(
                horizontal = if (compact) 10.dp else 14.dp,
                vertical = if (compact) 6.dp else 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
    ) {
        Text(
            text = prefix,
            color = if (isFocused) TvColors.AccentInk else TvColors.TextSecondary,
            fontSize = if (compact) 11.sp else 12.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            color = textColor,
            fontSize = if (compact) 12.sp else 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (maxLabelWidth != Dp.Unspecified) Modifier.widthIn(max = maxLabelWidth) else Modifier,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvHeroBanner(
    eyebrow: String,
    media: MediaItem,
    imageLoader: ImageLoader,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    compact: Boolean = false,
    primaryFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    primaryTestTag: String? = null,
    secondaryTestTag: String? = null,
) {
    val layout = LocalAppLayout.current
    val imgUrl = getBestImage(media.images, preferHero = true)
    val dur = media.durationFormattedHHMM?.takeIf { it.isNotBlank() } ?: formatDuration(media.duration)
    val langCount = media.availableLanguages?.size ?: 0
    val bannerHeight: Dp = if (compact) layout.heroCompactBannerHeightDp.dp else layout.heroBannerHeightDp.dp
    val isCompactLayout = layout.isCompact

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = layout.horizontalPaddingDp.dp)
            .height(bannerHeight)
            .clip(RoundedCornerShape(if (isCompactLayout) 16.dp else 18.dp))
            .background(TvColors.BgElevated)
            .border(1.dp, TvColors.Border, RoundedCornerShape(if (isCompactLayout) 16.dp else 18.dp)),
    ) {
        NetworkImage(
            url = imgUrl,
            imageLoader = imageLoader,
            maxWidthPx = 1280,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isCompactLayout) {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x3308090C),
                                Color(0xB308090C),
                                Color(0xF508090C),
                            ),
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEE08090C),
                                Color(0xB308090C),
                                Color(0x3308090C),
                            ),
                        )
                    },
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(if (isCompactLayout) 16.dp else 28.dp)
                .fillMaxWidth(layout.heroContentWidthFraction),
            verticalArrangement = Arrangement.spacedBy(if (isCompactLayout) 8.dp else 10.dp),
        ) {
            Text(
                text = eyebrow.uppercase(),
                color = TvColors.TextSecondary,
                fontSize = if (isCompactLayout) 11.sp else 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            )
            Text(
                text = media.title.orEmpty(),
                color = TvColors.TextPrimary,
                fontSize = when {
                    isCompactLayout && compact -> 20.sp
                    isCompactLayout -> 22.sp
                    compact -> 26.sp
                    else -> 32.sp
                },
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeroMetaChip("Стриминг HD")
                if (dur.isNotBlank()) HeroMetaChip(dur)
                if (langCount > 0) HeroMetaChip("$langCount яз.")
            }
            Spacer(modifier = Modifier.height(if (isCompactLayout) 2.dp else 4.dp))
            val hasSecondary = !secondaryLabel.isNullOrBlank() && onSecondary != null
            val primaryBtnFocus = primaryFocusRequester ?: remember { FocusRequester() }
            val secondaryBtnFocus = remember { FocusRequester() }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(if (isCompactLayout) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TvPillButton(
                    text = primaryLabel,
                    onClick = onPrimary,
                    primary = true,
                    compact = isCompactLayout,
                    focusRequester = primaryBtnFocus,
                    modifier = Modifier
                        .then(if (primaryTestTag != null) Modifier.testTag(primaryTestTag) else Modifier)
                        .linearFocusOrder(
                            left = null,
                            right = if (hasSecondary) secondaryBtnFocus else null,
                            up = upFocusRequester,
                            down = downFocusRequester,
                        ),
                )
                if (!secondaryLabel.isNullOrBlank() && onSecondary != null) {
                    TvPillButton(
                        text = secondaryLabel,
                        onClick = onSecondary,
                        primary = false,
                        compact = isCompactLayout,
                        focusRequester = secondaryBtnFocus,
                        modifier = Modifier
                            .then(if (secondaryTestTag != null) Modifier.testTag(secondaryTestTag) else Modifier)
                            .linearFocusOrder(
                                left = primaryBtnFocus,
                                right = null,
                                up = upFocusRequester,
                                down = downFocusRequester,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetaChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x26FFFFFF))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = TvColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun TvVideoRailSection(
    title: String,
    totalCount: Int,
    videos: List<MediaItem>,
    imageLoader: ImageLoader,
    onPlayVideo: (Int) -> Unit,
    onPlayAll: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onSeeAll: (() -> Unit)? = null,
    firstCardFocusRequester: FocusRequester? = null,
    headerFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    railTestTagPrefix: String? = null,
) {
    val layout = LocalAppLayout.current
    val railListState = rememberLazyListState()
    val totalRailItems = videos.size + if (onSeeAll != null) 1 else 0
    var lastFocusedIndex by remember(totalRailItems) { mutableIntStateOf(0) }
    val entryIndex by remember(totalRailItems) {
        derivedStateOf {
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = railListState.layoutInfo.visibleItemsInfo.map { it.index },
                totalItems = totalRailItems,
                lastFocusedIndex = lastFocusedIndex,
            )
        }
    }
    val railEntryFocus = firstCardFocusRequester ?: remember { FocusRequester() }
    val firstHeaderId = when {
        onPlayAll != null -> "playAll"
        onShuffle != null -> "shuffle"
        onSeeAll != null -> "seeAll"
        else -> null
    }
    val hdrReqs = remember(firstHeaderId, headerFocusRequester) {
        mapOf(
            "playAll" to if (firstHeaderId == "playAll" && headerFocusRequester != null) headerFocusRequester else FocusRequester(),
            "shuffle" to if (firstHeaderId == "shuffle" && headerFocusRequester != null) headerFocusRequester else FocusRequester(),
            "seeAll" to if (firstHeaderId == "seeAll" && headerFocusRequester != null) headerFocusRequester else FocusRequester(),
        )
    }
    val hdrNeighbors = remember(onPlayAll != null, onShuffle != null, onSeeAll != null) {
        TvFocusLogic.resolveLinearNeighbors(
            listOf(
                FocusSlot("playAll", onPlayAll != null),
                FocusSlot("shuffle", onShuffle != null),
                FocusSlot("seeAll", onSeeAll != null),
            ),
        )
    }
    val firstHeaderActionFocus = firstHeaderId?.let(hdrReqs::get)

    fun headerActionMod(id: String): Modifier {
        val n = hdrNeighbors[id]
        val tagMod = if (railTestTagPrefix != null) Modifier.testTag("${railTestTagPrefix}_$id") else Modifier
        return tagMod.linearFocusOrder(
            left = n?.left?.let(hdrReqs::get),
            right = n?.right?.let(hdrReqs::get),
            up = upFocusRequester,
            down = if (totalRailItems > 0) railEntryFocus else downFocusRequester,
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 10.dp else 12.dp),
    ) {
        if (layout.isCompact) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layout.horizontalPaddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = title,
                        color = TvColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(TvDimens.PillCorner))
                            .background(Color(0x16FFFFFF))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = totalCount.toString(),
                            color = TvColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onPlayAll != null) {
                        TvPillButton(
                            text = "▶ Все",
                            onClick = onPlayAll,
                            compact = true,
                            focusRequester = hdrReqs["playAll"],
                            modifier = headerActionMod("playAll"),
                        )
                    }
                    if (onShuffle != null) {
                        TvPillButton(
                            text = "🔀",
                            onClick = onShuffle,
                            compact = true,
                            focusRequester = hdrReqs["shuffle"],
                            modifier = headerActionMod("shuffle"),
                        )
                    }
                    if (onSeeAll != null) {
                        TvPillButton(
                            text = "Все →",
                            onClick = onSeeAll,
                            compact = true,
                            focusRequester = hdrReqs["seeAll"],
                            modifier = headerActionMod("seeAll"),
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layout.horizontalPaddingDp.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        text = title,
                        color = TvColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(TvDimens.PillCorner))
                            .background(Color(0x16FFFFFF))
                            .padding(horizontal = 9.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = totalCount.toString(),
                            color = TvColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 12.dp),
                ) {
                    if (onPlayAll != null) {
                        TvPillButton(
                            text = "▶ Все",
                            onClick = onPlayAll,
                            compact = true,
                            focusRequester = hdrReqs["playAll"],
                            modifier = headerActionMod("playAll"),
                        )
                    }
                    if (onShuffle != null) {
                        TvPillButton(
                            text = "🔀 Случайно",
                            onClick = onShuffle,
                            compact = true,
                            focusRequester = hdrReqs["shuffle"],
                            modifier = headerActionMod("shuffle"),
                        )
                    }
                    if (onSeeAll != null) {
                        TvPillButton(
                            text = "Смотреть все →",
                            onClick = onSeeAll,
                            compact = true,
                            focusRequester = hdrReqs["seeAll"],
                            modifier = headerActionMod("seeAll"),
                        )
                    }
                }
            }
        }

        LazyRow(
            state = railListState,
            contentPadding = PaddingValues(horizontal = layout.horizontalPaddingDp.dp),
            horizontalArrangement = Arrangement.spacedBy(if (layout.isCompact) 12.dp else 16.dp),
        ) {
            itemsIndexed(
                items = videos,
                key = { idx, item -> "${item.languageAgnosticNaturalKey ?: item.guid ?: item.title}_$idx" },
            ) { index, media ->
                TvVideoCard(
                    media = media,
                    imageLoader = imageLoader,
                    onClick = { onPlayVideo(index) },
                    focusRequester = if (index == entryIndex) railEntryFocus else null,
                    modifier = Modifier
                        .width(layout.videoRailCardWidthDp.dp)
                        .then(if (railTestTagPrefix != null) Modifier.testTag("${railTestTagPrefix}_card_$index") else Modifier)
                        .onFocusChanged { if (it.isFocused) lastFocusedIndex = index }
                        .focusProperties {
                            if (firstHeaderActionFocus != null) {
                                up = firstHeaderActionFocus
                            } else if (upFocusRequester != null) {
                                up = upFocusRequester
                            }
                            if (downFocusRequester != null) {
                                down = downFocusRequester
                            }
                            if (index == 0) {
                                left = FocusRequester.Cancel
                            }
                            if (index == videos.lastIndex && onSeeAll == null) {
                                right = FocusRequester.Cancel
                            }
                        },
                )
            }
            if (onSeeAll != null) {
                val seeAllIndex = videos.size
                item(key = "see_all_card") {
                    TvSeeAllCard(
                        count = totalCount,
                        onClick = onSeeAll,
                        cardHeight = layout.seeAllCardHeightDp.dp,
                        focusRequester = if (seeAllIndex == entryIndex) railEntryFocus else null,
                        modifier = Modifier
                            .width(layout.seeAllCardWidthDp.dp)
                            .then(if (railTestTagPrefix != null) Modifier.testTag("${railTestTagPrefix}_see_all_card") else Modifier)
                            .onFocusChanged { if (it.isFocused) lastFocusedIndex = seeAllIndex }
                            .focusProperties {
                                if (firstHeaderActionFocus != null) {
                                    up = firstHeaderActionFocus
                                } else if (upFocusRequester != null) {
                                    up = upFocusRequester
                                }
                                if (downFocusRequester != null) {
                                    down = downFocusRequester
                                }
                                right = FocusRequester.Cancel
                            },
                    )
                }
            }
        }
    }
}

@Composable
fun TvVideoCard(
    media: MediaItem,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(TvDimens.CardCorner)
    val thumb = getBestImage(media.images, preferHero = false)
    val dur = media.durationFormattedHHMM?.takeIf { it.isNotBlank() } ?: formatDuration(media.duration)

    Column(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(if (isFocused) TvColors.BgSurface else TvColors.BgCard)
            .border(
                width = if (isFocused) 3.dp else 1.dp,
                color = if (isFocused) TvColors.FocusRing else TvColors.Border,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color(0xFF0E1016)),
        ) {
            NetworkImage(
                url = thumb,
                imageLoader = imageLoader,
                maxWidthPx = 560,
                fallbackTitle = media.title ?: "Видео",
                modifier = Modifier.fillMaxSize(),
            )
            if (dur.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC08090C))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = dur,
                        color = TvColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = media.title ?: "Видео",
                color = TvColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Medium,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TvSeeAllCard(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardHeight: Dp = 192.dp,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(TvDimens.CardCorner)

    Box(
        modifier = modifier
            .height(cardHeight)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(if (isFocused) TvColors.BgSurface else TvColors.BgCard)
            .border(
                width = if (isFocused) 3.dp else 1.dp,
                color = if (isFocused) TvColors.FocusRing else TvColors.BorderStrong,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = "→", color = TvColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(text = "Смотреть все", color = TvColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(text = "$count видео", color = TvColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun TvCategoryCard(
    category: CategoryItem,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(TvDimens.CardCorner)
    val thumb = getBestImage(category.images, preferHero = false)

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(TvColors.BgCard)
            .border(
                width = if (isFocused) 3.dp else 1.dp,
                color = if (isFocused) TvColors.FocusRing else TvColors.Border,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        NetworkImage(
            url = thumb,
            imageLoader = imageLoader,
            maxWidthPx = 560,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x2208090C), Color(0xDE08090C)),
                    ),
                ),
        )
        Text(
            text = category.name ?: category.key,
            color = TvColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
        )
    }
}

@Composable
fun TvLoadingScreen(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CircularProgressIndicator(
                color = TvColors.Accent,
                strokeWidth = 3.dp,
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = message,
                color = TvColors.TextSecondary,
                fontSize = 16.sp,
            )
        }
    }
}

@Composable
fun TvErrorScreen(
    message: String,
    onRetry: () -> Unit,
) {
    val retryFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { retryFocus.requestFocus() }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 48.dp),
        ) {
            Text(
                text = "Ошибка загрузки",
                color = TvColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = message,
                color = TvColors.TextSecondary,
                fontSize = 15.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            TvPillButton(
                text = "Повторить",
                onClick = onRetry,
                primary = true,
                focusRequester = retryFocus,
            )
        }
    }
}

@Composable
fun TvOfflineBanner(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(TvDimens.PillCorner))
            .background(Color(0xEB1A1114))
            .border(1.dp, TvColors.Danger, RoundedCornerShape(TvDimens.PillCorner))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(TvColors.Danger),
        )
        Text(
            text = "Нет подключения к интернету. Проверьте настройки сети.",
            color = TvColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
