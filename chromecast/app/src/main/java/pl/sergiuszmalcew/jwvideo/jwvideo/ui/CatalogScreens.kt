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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sergiuszmalcew.jwvideo.data.CategoryItem
import pl.sergiuszmalcew.jwvideo.data.ImageLoader
import pl.sergiuszmalcew.jwvideo.data.MediaItem

@Composable
fun HomeCatalogContent(
    state: ScreenContentState.HomeLoaded,
    imageLoader: ImageLoader,
    scrollToCategoriesTick: Int,
    onOpenPlayer: (List<MediaItem>, Int, String) -> Unit,
    onOpenCategory: (String, String) -> Unit,
) {
    val listState = rememberLazyListState()
    val heroFocus = remember { FocusRequester() }
    val data = state.data
    val featured = data.featuredVideos.firstOrNull() ?: data.latestVideos.firstOrNull()
    val featuredTitle = data.featuredCategory?.name ?: "ИЗБРАННОЕ"
    val latestTitle = data.latestCategory?.name ?: "Новые видео"
    val categoryRows = remember(data.categories) { data.categories.chunked(4) }

    LaunchedEffect(Unit) {
        runCatching { heroFocus.requestFocus() }
    }

    LaunchedEffect(scrollToCategoriesTick) {
        if (scrollToCategoriesTick > 0 && categoryRows.isNotEmpty()) {
            val targetIdx = (if (featured != null) 1 else 0) + (if (data.latestVideos.isNotEmpty()) 1 else 0)
            listState.animateScrollToItem(targetIdx)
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
                )
            }
        }

        if (data.latestVideos.isNotEmpty()) {
            item(key = "home_latest") {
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
                )
            }
        }

        if (categoryRows.isNotEmpty()) {
            item(key = "home_categories_header") {
                SectionHeaderRow(title = "Категории видео", count = data.categories.size)
            }
            items(categoryRows, key = { row -> row.joinToString("_") { it.key } }) { row ->
                CategoryGridRow(
                    categories = row,
                    imageLoader = imageLoader,
                    onOpenCategory = onOpenCategory,
                )
            }
        }
    }
}

@Composable
fun ContainerCategoryContent(
    state: ScreenContentState.ContainerCategoryLoaded,
    imageLoader: ImageLoader,
    onOpenPlayer: (List<MediaItem>, Int, String) -> Unit,
    onOpenCategory: (String, String) -> Unit,
) {
    val cat = state.category
    val catTitle = cat.name ?: cat.key
    val nestedRows = remember(state.nestedContainers) { state.nestedContainers.chunked(4) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item(key = "container_header") {
            CategoryHeaderBlock(
                breadcrumb = state.breadcrumb,
                title = catTitle,
                description = cat.description,
                count = null,
                hasActions = state.combinedQueue.isNotEmpty(),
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
                val subTitle = featuredSub.name ?: "ИЗБРАННОЕ"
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
                )
            }
        }

        if (nestedRows.isNotEmpty()) {
            item(key = "container_nested_header") {
                SectionHeaderRow(title = "Разделы", count = state.nestedContainers.size)
            }
            items(nestedRows, key = { row -> "nested_" + row.joinToString("_") { it.key } }) { row ->
                CategoryGridRow(
                    categories = row,
                    imageLoader = imageLoader,
                    onOpenCategory = onOpenCategory,
                )
            }
        }

        items(state.rails, key = { it.id }) { rail ->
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
    onOpenPlayer: (List<MediaItem>, Int, String) -> Unit,
    onLoadMore: () -> Unit,
) {
    val cat = state.category
    val catTitle = cat.name ?: cat.key
    val indexedRows = remember(state.videos) {
        state.videos.mapIndexed { index, media -> index to media }.chunked(4)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "leaf_header") {
            CategoryHeaderBlock(
                breadcrumb = state.breadcrumb,
                title = catTitle,
                description = cat.description,
                count = state.totalCount,
                hasActions = state.videos.isNotEmpty(),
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
            items(indexedRows, key = { row -> "leaf_row_${row.first().first}" }) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = TvDimens.SafeHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    for (slot in 0 until 4) {
                        val pair = row.getOrNull(slot)
                        if (pair != null) {
                            TvVideoCard(
                                media = pair.second,
                                imageLoader = imageLoader,
                                onClick = { onOpenPlayer(state.videos, pair.first, catTitle) },
                                modifier = Modifier.weight(1f),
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
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    val crumbsText = (breadcrumb.map { it.title } + title).joinToString("  ›  ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TvDimens.SafeHorizontal),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = crumbsText,
            color = TvColors.TextMuted,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
                    TvPillButton("▶  Воспроизвести все", primary = true, onClick = onPlayAll)
                    TvPillButton("🔀  В случайном порядке", primary = false, onClick = onShuffle)
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TvDimens.SafeHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = TvColors.TextPrimary,
            fontSize = 20.sp,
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
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TvDimens.SafeHorizontal),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        for (slot in 0 until 4) {
            val cat = categories.getOrNull(slot)
            if (cat != null) {
                TvCategoryCard(
                    category = cat,
                    imageLoader = imageLoader,
                    onClick = { onOpenCategory(cat.key, cat.name ?: cat.key) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EmptyCategoryMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TvDimens.SafeHorizontal, vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = TvColors.TextSecondary, fontSize = 16.sp)
    }
}
