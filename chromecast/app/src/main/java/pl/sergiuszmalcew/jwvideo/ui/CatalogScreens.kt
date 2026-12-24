package pl.sergiuszmalcew.jwvideo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import pl.sergiuszmalcew.jwvideo.data.CategoryItem
import pl.sergiuszmalcew.jwvideo.data.ImageLoader
import pl.sergiuszmalcew.jwvideo.data.MediaItem

@Composable
fun HomeCatalogContent(
    state: ScreenContentState.HomeLoaded,
    imageLoader: ImageLoader,
    scrollToCategoriesTick: Int,
    firstContentFocus: FocusRequester = remember { FocusRequester() },
    onOpenPlayer: (List<MediaItem>, Int, String) -> Unit,
    onOpenCategory: (String, String) -> Unit,
) {
    val layout = LocalAppLayout.current
    val cols = layout.gridColumns
    val listState = rememberLazyListState()
    val data = state.data
    val featured = data.featuredVideos.firstOrNull() ?: data.latestVideos.firstOrNull()
    val featuredTitle = data.featuredCategory?.name ?: "ИЗБРАННОЕ"
    val latestTitle = data.latestCategory?.name ?: "Новые видео"
    val categoryRows = remember(data.categories, cols) { data.categories.chunked(cols) }

    val tracker = remember { FocusAttachmentTracker() }
    val heroFocus = if (featured != null) firstContentFocus else remember { FocusRequester() }
    val latestHeaderFocus = remember { FocusRequester() }
    val latestEntryFocus = if (featured == null && data.latestVideos.isNotEmpty()) {
        firstContentFocus
    } else {
        remember { FocusRequester() }
    }
    val firstCategoryFocus = if (featured == null && data.latestVideos.isEmpty() && categoryRows.isNotEmpty()) {
        firstContentFocus
    } else {
        remember { FocusRequester() }
    }

    LaunchedEffect(layout.isTv) {
        if (layout.isTv) {
            withFrameNanos { }
            runCatching { firstContentFocus.requestFocus() }
        }
    }

    LaunchedEffect(scrollToCategoriesTick) {
        if (scrollToCategoriesTick > 0 && categoryRows.isNotEmpty()) {
            val targetIdx = (if (featured != null) 1 else 0) + (if (data.latestVideos.isNotEmpty()) 1 else 0)
            listState.animateScrollToItem(targetIdx)
            if (layout.isTv) {
                withFrameNanos { }
                runCatching { firstCategoryFocus.requestFocus() }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        if (featured != null) {
            item(key = "home_hero") {
                TrackFocusAttachment(tracker, "home_hero")
                val heroDown = when {
                    data.latestVideos.isNotEmpty() && tracker.isAttached("home_latest") -> latestHeaderFocus
                    categoryRows.isNotEmpty() && tracker.isAttached("home_cat_0") -> firstCategoryFocus
                    else -> null
                }
                TvHeroBanner(
                    eyebrow = featuredTitle,
                    media = featured,
                    imageLoader = imageLoader,
                    primaryLabel = "▶  Смотреть",
                    onPrimary = {
                        onOpenPlayer(state.watchAllQueue, 0, featuredTitle)
                    },
                    secondaryLabel = "▶  Начать просмотр",
                    onSecondary = {
                        onOpenPlayer(PlayerLogic.shufflePlaylist(state.watchAllQueue), 0, "Непрерывный просмотр")
                    },
                    primaryFocusRequester = heroFocus,
                    downFocusRequester = heroDown,
                    primaryTestTag = "hero_primary",
                    secondaryTestTag = "hero_secondary",
                )
            }
        }

        if (data.latestVideos.isNotEmpty()) {
            item(key = "home_latest") {
                TrackFocusAttachment(tracker, "home_latest")
                TvVideoRailSection(
                    title = latestTitle,
                    totalCount = data.latestVideos.size,
                    videos = data.latestVideos.take(18),
                    imageLoader = imageLoader,
                    onPlayVideo = { idx -> onOpenPlayer(data.latestVideos, idx, latestTitle) },
                    onPlayAll = { onOpenPlayer(data.latestVideos, 0, latestTitle) },
                    onShuffle = {
                        onOpenPlayer(PlayerLogic.shufflePlaylist(data.latestVideos), 0, "$latestTitle · Случайно")
                    },
                    onSeeAll = { onOpenCategory("LatestVideos", latestTitle) },
                    firstCardFocusRequester = latestEntryFocus,
                    headerFocusRequester = latestHeaderFocus,
                    upFocusRequester = if (featured != null && tracker.isAttached("home_hero")) heroFocus else null,
                    downFocusRequester = if (categoryRows.isNotEmpty() && tracker.isAttached("home_cat_0")) firstCategoryFocus else null,
                    railTestTagPrefix = "latest",
                )
            }
        }

        if (categoryRows.isNotEmpty()) {
            item(key = "home_categories_header") {
                SectionHeaderRow(title = "Категории видео", count = data.categories.size)
            }
            itemsIndexed(
                items = categoryRows,
                key = { _, row -> row.joinToString("_") { it.key } },
            ) { rowIndex, row ->
                val rowTag = "home_cat_$rowIndex"
                TrackFocusAttachment(tracker, rowTag)
                val upTarget = when {
                    rowIndex == 0 && data.latestVideos.isNotEmpty() && tracker.isAttached("home_latest") -> latestEntryFocus
                    rowIndex == 0 && featured != null && tracker.isAttached("home_hero") -> heroFocus
                    else -> null
                }
                CategoryGridRow(
                    categories = row,
                    imageLoader = imageLoader,
                    onOpenCategory = onOpenCategory,
                    columns = cols,
                    horizontalPaddingDp = layout.horizontalPaddingDp,
                    itemSpacingDp = if (layout.isCompact) 12 else 16,
                    firstCardFocusRequester = if (rowIndex == 0) firstCategoryFocus else null,
                    upFocusRequester = upTarget,
                    cardTagOffset = rowIndex * cols,
                    cardTagPrefix = "cat",
                )
            }
        }
    }
}

@Composable
fun ContainerCategoryContent(
    state: ScreenContentState.ContainerCategoryLoaded,
    imageLoader: ImageLoader,
    firstContentFocus: FocusRequester = remember(state.category.key) { FocusRequester() },
    onOpenPlayer: (List<MediaItem>, Int, String) -> Unit,
    onOpenCategory: (String, String) -> Unit,
) {
    val layout = LocalAppLayout.current
    val cols = layout.gridColumns
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val cat = state.category
    val catTitle = cat.name ?: cat.key
    val nestedRows = remember(state.nestedContainers, cols) { state.nestedContainers.chunked(cols) }
    val hasHeaderActions = state.combinedQueue.isNotEmpty()
    val hasFeaturedHero = state.featuredSubCategory != null && state.featuredVideos.isNotEmpty()
    val firstNonEmptyRailIdx = remember(state.rails) { state.rails.indexOfFirst { it.videos.isNotEmpty() } }
    val initialTarget = remember(
        hasFeaturedHero,
        nestedRows.size,
        firstNonEmptyRailIdx,
        hasHeaderActions,
    ) {
        TvFocusLogic.resolveContainerInitialTarget(
            hasFeaturedHero = hasFeaturedHero,
            hasNestedContainers = nestedRows.isNotEmpty(),
            hasRailVideos = firstNonEmptyRailIdx >= 0,
            hasHeaderActions = hasHeaderActions,
        )
    }

    val tracker = remember(cat.key) { FocusAttachmentTracker() }
    val catHeaderFocus = remember(cat.key, initialTarget) {
        if (initialTarget == CatalogInitialTarget.HEADER_PLAY_ALL) firstContentFocus else FocusRequester()
    }
    val heroPrimaryFocus = remember(cat.key, initialTarget) {
        if (initialTarget == CatalogInitialTarget.HERO_PRIMARY) firstContentFocus else FocusRequester()
    }
    val firstNestedFocus = remember(cat.key, initialTarget) {
        if (initialTarget == CatalogInitialTarget.FIRST_NESTED_CATEGORY) firstContentFocus else FocusRequester()
    }
    val lastNestedFocus = remember(cat.key, nestedRows.size, firstNestedFocus) {
        if (nestedRows.size <= 1) firstNestedFocus else FocusRequester()
    }
    val railHeaderRequesters = remember(cat.key, state.rails.size) {
        List(state.rails.size) { FocusRequester() }
    }
    val railEntryRequesters = remember(cat.key, state.rails.size, initialTarget, firstNonEmptyRailIdx) {
        List(state.rails.size) { idx ->
            if (idx == firstNonEmptyRailIdx && initialTarget == CatalogInitialTarget.FIRST_RAIL_VIDEO) {
                firstContentFocus
            } else {
                FocusRequester()
            }
        }
    }

    LaunchedEffect(cat.key, initialTarget, layout.isTv) {
        if (layout.isTv && initialTarget != CatalogInitialTarget.NONE) {
            withFrameNanos { }
            runCatching { firstContentFocus.requestFocus() }
        }
    }

    val scrollHeaderTop: () -> Unit = {
        scope.launch {
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.animateScrollToItem(0)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item(key = "container_header") {
            if (hasHeaderActions) {
                TrackFocusAttachment(tracker, "cat_header")
            }
            val headerDown = when {
                hasFeaturedHero && tracker.isAttached("cat_hero") -> heroPrimaryFocus
                nestedRows.isNotEmpty() && tracker.isAttached("nested_0") -> firstNestedFocus
                state.rails.isNotEmpty() && tracker.isAttached("rail_0") -> railHeaderRequesters[0]
                else -> null
            }
            CategoryHeaderBlock(
                breadcrumb = state.breadcrumb,
                title = catTitle,
                description = cat.description,
                count = null,
                hasActions = hasHeaderActions,
                primaryFocusRequester = catHeaderFocus,
                downFocusRequester = headerDown,
                onHeaderFocused = scrollHeaderTop,
                onPlayAll = { onOpenPlayer(state.combinedQueue, 0, catTitle) },
                onShuffle = {
                    onOpenPlayer(PlayerLogic.shufflePlaylist(state.combinedQueue), 0, "$catTitle · Случайно")
                },
            )
        }

        val featuredSub = state.featuredSubCategory
        val featuredVideo = state.featuredVideos.firstOrNull()
        if (featuredSub != null && featuredVideo != null) {
            item(key = "container_featured") {
                TrackFocusAttachment(tracker, "cat_hero")
                val subTitle = featuredSub.name ?: "ИЗБРАННОЕ"
                val heroDown = when {
                    nestedRows.isNotEmpty() && tracker.isAttached("nested_0") -> firstNestedFocus
                    state.rails.isNotEmpty() && tracker.isAttached("rail_0") -> railHeaderRequesters[0]
                    else -> null
                }
                TvHeroBanner(
                    eyebrow = subTitle,
                    media = featuredVideo,
                    imageLoader = imageLoader,
                    compact = true,
                    primaryLabel = "▶  Смотреть",
                    onPrimary = { onOpenPlayer(state.featuredVideos, 0, featuredSub.name ?: catTitle) },
                    secondaryLabel = if (state.featuredVideos.size > 1) {
                        "Все избранные (${state.featuredVideos.size})"
                    } else {
                        null
                    },
                    onSecondary = if (state.featuredVideos.size > 1) {
                        { onOpenCategory(featuredSub.key, subTitle) }
                    } else {
                        null
                    },
                    primaryFocusRequester = heroPrimaryFocus,
                    upFocusRequester = if (hasHeaderActions && tracker.isAttached("cat_header")) catHeaderFocus else null,
                    downFocusRequester = heroDown,
                    primaryTestTag = "cat_hero_primary",
                    secondaryTestTag = "cat_hero_secondary",
                )
            }
        }

        if (nestedRows.isNotEmpty()) {
            item(key = "container_nested_header") {
                SectionHeaderRow(title = "Разделы", count = state.nestedContainers.size)
            }
            itemsIndexed(
                items = nestedRows,
                key = { _, row -> "nested_" + row.joinToString("_") { it.key } },
            ) { rowIndex, row ->
                val rowTag = "nested_$rowIndex"
                TrackFocusAttachment(tracker, rowTag)
                val upTarget = when {
                    rowIndex == 0 && hasFeaturedHero && tracker.isAttached("cat_hero") -> heroPrimaryFocus
                    rowIndex == 0 && hasHeaderActions && tracker.isAttached("cat_header") -> catHeaderFocus
                    else -> null
                }
                val downTarget = if (rowIndex == nestedRows.lastIndex && state.rails.isNotEmpty() && tracker.isAttached("rail_0")) {
                    railHeaderRequesters[0]
                } else {
                    null
                }
                CategoryGridRow(
                    categories = row,
                    imageLoader = imageLoader,
                    onOpenCategory = onOpenCategory,
                    columns = cols,
                    horizontalPaddingDp = layout.horizontalPaddingDp,
                    itemSpacingDp = if (layout.isCompact) 12 else 16,
                    firstCardFocusRequester = when (rowIndex) {
                        0 -> firstNestedFocus
                        nestedRows.lastIndex -> lastNestedFocus
                        else -> null
                    },
                    upFocusRequester = upTarget,
                    downFocusRequester = downTarget,
                    cardTagOffset = rowIndex * cols,
                    cardTagPrefix = "nested_cat",
                )
            }
        }

        itemsIndexed(state.rails, key = { _, it -> it.id }) { railIndex, rail ->
            TrackFocusAttachment(tracker, "rail_$railIndex")
            val upTarget = when {
                railIndex > 0 && tracker.isAttached("rail_${railIndex - 1}") -> railEntryRequesters[railIndex - 1]
                railIndex == 0 && nestedRows.isNotEmpty() && tracker.isAttached("nested_${nestedRows.lastIndex}") -> lastNestedFocus
                railIndex == 0 && hasFeaturedHero && tracker.isAttached("cat_hero") -> heroPrimaryFocus
                railIndex == 0 && hasHeaderActions && tracker.isAttached("cat_header") -> catHeaderFocus
                else -> null
            }
            val downTarget = if (railIndex < state.rails.lastIndex && tracker.isAttached("rail_${railIndex + 1}")) {
                railHeaderRequesters[railIndex + 1]
            } else {
                null
            }
            TvVideoRailSection(
                title = rail.title,
                totalCount = rail.videos.size,
                videos = rail.videos.take(20),
                imageLoader = imageLoader,
                onPlayVideo = { idx -> onOpenPlayer(rail.videos, idx, rail.title) },
                onPlayAll = { onOpenPlayer(rail.videos, 0, rail.title) },
                onShuffle = {
                    onOpenPlayer(PlayerLogic.shufflePlaylist(rail.videos), 0, "${rail.title} · Случайно")
                },
                onSeeAll = { onOpenCategory(rail.key, rail.title) },
                firstCardFocusRequester = railEntryRequesters[railIndex],
                headerFocusRequester = railHeaderRequesters[railIndex],
                upFocusRequester = upTarget,
                downFocusRequester = downTarget,
                railTestTagPrefix = "rail_$railIndex",
            )
        }

        if (nestedRows.isEmpty() && state.rails.isEmpty() && state.featuredVideos.isEmpty()) {
            item(key = "container_empty") {
                EmptyCategoryMessage("В этой категории пока нет видео на выбранном языке.")
            }
        }
    }
}

@Composable
fun LeafCategoryContent(
    state: ScreenContentState.LeafCategoryLoaded,
    imageLoader: ImageLoader,
    firstContentFocus: FocusRequester = remember(state.category.key) { FocusRequester() },
    onOpenPlayer: (List<MediaItem>, Int, String) -> Unit,
    onLoadMore: () -> Unit,
) {
    val layout = LocalAppLayout.current
    val cols = layout.gridColumns
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val cat = state.category
    val catTitle = cat.name ?: cat.key
    val indexedRows = remember(state.videos, cols) {
        state.videos.mapIndexed { index, media -> index to media }.chunked(cols)
    }
    val hasHeaderActions = state.videos.isNotEmpty()
    val initialTarget = remember(hasHeaderActions) {
        TvFocusLogic.resolveLeafInitialTarget(
            hasVideos = hasHeaderActions,
            hasHeaderActions = hasHeaderActions,
        )
    }

    val tracker = remember(cat.key) { FocusAttachmentTracker() }
    val catHeaderFocus = remember(cat.key, initialTarget) {
        if (initialTarget == CatalogInitialTarget.HEADER_PLAY_ALL) firstContentFocus else FocusRequester()
    }
    val firstLeafCardFocus = remember(cat.key, initialTarget) {
        if (initialTarget == CatalogInitialTarget.FIRST_LEAF_VIDEO) firstContentFocus else FocusRequester()
    }

    LaunchedEffect(cat.key, initialTarget, layout.isTv) {
        if (layout.isTv && initialTarget != CatalogInitialTarget.NONE) {
            withFrameNanos { }
            runCatching { firstContentFocus.requestFocus() }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "leaf_header") {
            if (hasHeaderActions) {
                TrackFocusAttachment(tracker, "leaf_header")
            }
            CategoryHeaderBlock(
                breadcrumb = state.breadcrumb,
                title = catTitle,
                description = cat.description,
                count = state.totalCount,
                hasActions = hasHeaderActions,
                primaryFocusRequester = catHeaderFocus,
                downFocusRequester = if (indexedRows.isNotEmpty() && tracker.isAttached("leaf_row_0")) firstLeafCardFocus else null,
                onHeaderFocused = {
                    scope.launch {
                        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                            listState.animateScrollToItem(0)
                        }
                    }
                },
                onPlayAll = { onOpenPlayer(state.videos, 0, catTitle) },
                onShuffle = {
                    onOpenPlayer(PlayerLogic.shufflePlaylist(state.videos), 0, "$catTitle · Случайно")
                },
            )
        }

        if (state.videos.isEmpty()) {
            item(key = "leaf_empty") {
                EmptyCategoryMessage("Нет доступных видео на выбранном языке.")
            }
        } else {
            itemsIndexed(indexedRows, key = { _, row -> "leaf_row_${row.first().first}" }) { rowIndex, row ->
                if (rowIndex == 0) {
                    TrackFocusAttachment(tracker, "leaf_row_0")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPaddingDp.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (layout.isCompact) 12.dp else 16.dp),
                ) {
                    for (slot in 0 until cols) {
                        val pair = row.getOrNull(slot)
                        if (pair != null) {
                            TvVideoCard(
                                media = pair.second,
                                imageLoader = imageLoader,
                                onClick = { onOpenPlayer(state.videos, pair.first, catTitle) },
                                focusRequester = if (rowIndex == 0 && slot == 0) firstLeafCardFocus else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("leaf_card_${pair.first}")
                                    .focusProperties {
                                        if (rowIndex == 0 && tracker.isAttached("leaf_header")) {
                                            up = catHeaderFocus
                                        }
                                        if (slot == 0) left = FocusRequester.Cancel
                                        if (slot == row.lastIndex) right = FocusRequester.Cancel
                                    },
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (state.videos.size < state.totalCount) {
            item(key = "leaf_load_more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TvPillButton(
                        text = if (state.isLoadingMore) {
                            "Загрузка…"
                        } else {
                            "Загрузить ещё (${state.videos.size} из ${state.totalCount})"
                        },
                        enabled = !state.isLoadingMore,
                        onClick = onLoadMore,
                        modifier = Modifier
                            .testTag("leaf_load_more")
                            .linearFocusOrder(
                                left = null,
                                right = null,
                                down = FocusRequester.Cancel,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryHeaderBlock(
    breadcrumb: List<BreadcrumbItem>,
    title: String,
    description: String?,
    count: Int?,
    hasActions: Boolean,
    primaryFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onHeaderFocused: (() -> Unit)? = null,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    val layout = LocalAppLayout.current
    val crumbsText = (breadcrumb.map { it.title } + title).joinToString("  ›  ")
    val playAllFocus = primaryFocusRequester ?: remember { FocusRequester() }
    val shuffleFocus = remember { FocusRequester() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = layout.horizontalPaddingDp.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = crumbsText,
            color = TvColors.TextMuted,
            fontSize = if (layout.isCompact) 12.sp else 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (layout.isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = title,
                            color = TvColors.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (count != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(TvDimens.PillCorner))
                                    .background(Color(0x18FFFFFF))
                                    .padding(horizontal = 9.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = count.toString(),
                                    color = TvColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    if (!description.isNullOrBlank()) {
                        Text(
                            text = description,
                            color = TvColors.TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (hasActions) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvPillButton(
                            text = "▶  Воспроизвести все",
                            primary = true,
                            compact = true,
                            onClick = onPlayAll,
                            focusRequester = playAllFocus,
                            modifier = Modifier
                                .testTag("cat_header_play_all")
                                .linearFocusOrder(
                                    left = null,
                                    right = shuffleFocus,
                                    down = downFocusRequester,
                                )
                                .onFocusChanged { if (it.isFocused) onHeaderFocused?.invoke() },
                        )
                        TvPillButton(
                            text = "🔀  Случайно",
                            primary = false,
                            compact = true,
                            onClick = onShuffle,
                            focusRequester = shuffleFocus,
                            modifier = Modifier
                                .testTag("cat_header_shuffle")
                                .linearFocusOrder(
                                    left = playAllFocus,
                                    right = null,
                                    down = downFocusRequester,
                                )
                                .onFocusChanged { if (it.isFocused) onHeaderFocused?.invoke() },
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = title,
                            color = TvColors.TextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (count != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(TvDimens.PillCorner))
                                    .background(Color(0x18FFFFFF))
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = count.toString(),
                                    color = TvColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    if (!description.isNullOrBlank()) {
                        Text(
                            text = description,
                            color = TvColors.TextSecondary,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (hasActions) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(start = 16.dp),
                    ) {
                        TvPillButton(
                            text = "▶  Воспроизвести все",
                            primary = true,
                            onClick = onPlayAll,
                            focusRequester = playAllFocus,
                            modifier = Modifier
                                .testTag("cat_header_play_all")
                                .linearFocusOrder(
                                    left = null,
                                    right = shuffleFocus,
                                    down = downFocusRequester,
                                )
                                .onFocusChanged { if (it.isFocused) onHeaderFocused?.invoke() },
                        )
                        TvPillButton(
                            text = "🔀  В случайном порядке",
                            primary = false,
                            onClick = onShuffle,
                            focusRequester = shuffleFocus,
                            modifier = Modifier
                                .testTag("cat_header_shuffle")
                                .linearFocusOrder(
                                    left = playAllFocus,
                                    right = null,
                                    down = downFocusRequester,
                                )
                                .onFocusChanged { if (it.isFocused) onHeaderFocused?.invoke() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(title: String, count: Int) {
    val layout = LocalAppLayout.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = layout.horizontalPaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = TvColors.TextPrimary,
            fontSize = if (layout.isCompact) 18.sp else 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(TvDimens.PillCorner))
                .background(Color(0x16FFFFFF))
                .padding(horizontal = 9.dp, vertical = 2.dp),
        ) {
            Text(
                text = count.toString(),
                color = TvColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun CategoryGridRow(
    categories: List<CategoryItem>,
    imageLoader: ImageLoader,
    onOpenCategory: (String, String) -> Unit,
    columns: Int = 4,
    horizontalPaddingDp: Int = 48,
    itemSpacingDp: Int = 16,
    firstCardFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    cardTagOffset: Int = 0,
    cardTagPrefix: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPaddingDp.dp),
        horizontalArrangement = Arrangement.spacedBy(itemSpacingDp.dp),
    ) {
        for (slot in 0 until columns) {
            val cat = categories.getOrNull(slot)
            if (cat != null) {
                TvCategoryCard(
                    category = cat,
                    imageLoader = imageLoader,
                    onClick = { onOpenCategory(cat.key, cat.name ?: cat.key) },
                    focusRequester = if (slot == 0) firstCardFocusRequester else null,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (cardTagPrefix != null) {
                                Modifier.testTag("${cardTagPrefix}_${cardTagOffset + slot}")
                            } else {
                                Modifier
                            },
                        )
                        .focusProperties {
                            if (upFocusRequester != null) up = upFocusRequester
                            if (downFocusRequester != null) down = downFocusRequester
                            if (slot == 0) left = FocusRequester.Cancel
                            if (slot == categories.lastIndex) right = FocusRequester.Cancel
                        },
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EmptyCategoryMessage(text: String) {
    val layout = LocalAppLayout.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = layout.horizontalPaddingDp.dp, vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = TvColors.TextSecondary, fontSize = 16.sp)
    }
}
