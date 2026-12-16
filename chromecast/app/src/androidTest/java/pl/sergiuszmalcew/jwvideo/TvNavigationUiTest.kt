package pl.sergiuszmalcew.jwvideo

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.sergiuszmalcew.jwvideo.data.CategoryItem
import pl.sergiuszmalcew.jwvideo.data.HomeData
import pl.sergiuszmalcew.jwvideo.data.ImageLoader
import pl.sergiuszmalcew.jwvideo.data.MediaItem
import pl.sergiuszmalcew.jwvideo.ui.BreadcrumbItem
import pl.sergiuszmalcew.jwvideo.ui.CategoryRail
import pl.sergiuszmalcew.jwvideo.ui.ContainerCategoryContent
import pl.sergiuszmalcew.jwvideo.ui.HomeCatalogContent
import pl.sergiuszmalcew.jwvideo.ui.LeafCategoryContent
import pl.sergiuszmalcew.jwvideo.ui.ScreenContentState

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class TvNavigationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fakeMedia(id: String, title: String) = MediaItem(
        guid = id,
        languageAgnosticNaturalKey = id,
        naturalKey = id,
        title = title,
        duration = 320.0,
        durationFormattedHHMM = "5:20",
    )

    private fun fakeVideos(prefix: String, count: Int): List<MediaItem> =
        (0 until count).map { i -> fakeMedia("${prefix}_$i", "$prefix Video $i") }

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput {
            pressKey(key)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun containerCategory_downUpBetweenRails_returnsToExactSameCardWithoutRightwardDrift() {
        val rail0Videos = fakeVideos("Report", 10)
        val rail1Videos = fakeVideos("Bethel", 10)
        val containerState = ScreenContentState.ContainerCategoryLoaded(
            category = CategoryItem(
                key = "VODOurOrganization",
                name = "Наша организация",
                type = "container",
            ),
            breadcrumb = listOf(BreadcrumbItem(null, "Главная")),
            featuredSubCategory = null,
            featuredVideos = emptyList(),
            nestedContainers = emptyList(),
            rails = listOf(
                CategoryRail(
                    id = "rail-Reports",
                    key = "VODReports",
                    title = "Отчёты и репортажи со всего мира",
                    videos = rail0Videos,
                ),
                CategoryRail(
                    id = "rail-Bethel",
                    key = "VODBethel",
                    title = "Вефиль",
                    videos = rail1Videos,
                ),
            ),
            combinedQueue = rail0Videos + rail1Videos,
        )

        composeRule.setContent {
            ContainerCategoryContent(
                state = containerState,
                imageLoader = ImageLoader(),
                onOpenPlayer = { _, _, _ -> },
                onOpenCategory = { _, _ -> },
            )
        }
        composeRule.waitForIdle()

        // Initial focus lands on Rail 0 Card 0
        composeRule.onNodeWithTag("rail_0_card_0").assertIsFocused()

        // Bounce Down -> Up (across Rail 1 Header) 4 times: must return to card 0 every time, never card 1 or 2!
        repeat(4) {
            press(Key.DirectionDown)
            composeRule.onNodeWithTag("rail_1_playAll").assertIsFocused()
            press(Key.DirectionUp)
            composeRule.onNodeWithTag("rail_0_card_0").assertIsFocused()
        }

        // Bounce Down -> Down (into Rail 1 Card 0) -> Up -> Up 4 times: still returns to exact card 0!
        repeat(4) {
            press(Key.DirectionDown)
            composeRule.onNodeWithTag("rail_1_playAll").assertIsFocused()
            press(Key.DirectionDown)
            composeRule.onNodeWithTag("rail_1_card_0").assertIsFocused()
            press(Key.DirectionUp)
            composeRule.onNodeWithTag("rail_1_playAll").assertIsFocused()
            press(Key.DirectionUp)
            composeRule.onNodeWithTag("rail_0_card_0").assertIsFocused()
        }

        // Move right to Card 2 in Rail 0, bounce Down -> Down -> Up -> Up -> returns to exact Card 2!
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("rail_0_card_2").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("rail_1_playAll").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("rail_1_card_0").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("rail_1_playAll").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("rail_0_card_2").assertIsFocused()
    }

    @Test
    fun containerCategory_scrolledRail_downFromEveryHeaderButtonEntersVisibleCard() {
        val rail0Videos = fakeVideos("Report", 12)
        val containerState = ScreenContentState.ContainerCategoryLoaded(
            category = CategoryItem(
                key = "VODOurOrganization",
                name = "Наша организация",
                type = "container",
            ),
            breadcrumb = listOf(BreadcrumbItem(null, "Главная")),
            featuredSubCategory = null,
            featuredVideos = emptyList(),
            nestedContainers = emptyList(),
            rails = listOf(
                CategoryRail(
                    id = "rail-Reports",
                    key = "VODReports",
                    title = "Отчёты и репортажи со всего мира",
                    videos = rail0Videos,
                ),
            ),
            combinedQueue = rail0Videos,
        )

        composeRule.setContent {
            ContainerCategoryContent(
                state = containerState,
                imageLoader = ImageLoader(),
                onOpenPlayer = { _, _, _ -> },
                onOpenCategory = { _, _ -> },
            )
        }
        composeRule.waitForIdle()

        // Scroll horizontally past card 0 (to card 4)
        repeat(4) { press(Key.DirectionRight) }
        composeRule.onNodeWithTag("rail_0_card_4").assertIsFocused()

        // Up -> playAll -> Down returns straight to card 4
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("rail_0_playAll").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("rail_0_card_4").assertIsFocused()

        // Up -> shuffle -> Down returns straight to card 4
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("rail_0_shuffle").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("rail_0_card_4").assertIsFocused()

        // Up -> seeAll -> Down returns straight to card 4
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("rail_0_seeAll").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("rail_0_card_4").assertIsFocused()
    }

    @Test
    fun homeCatalog_downUpBetweenHeroLatestAndCategories_preservesExactFocus() {
        val featured = fakeMedia("feat_0", "Избранное видео")
        val latestVideos = fakeVideos("Latest", 8)
        val categories = (0 until 6).map { idx ->
            CategoryItem(key = "cat_$idx", name = "Категория $idx", type = "container")
        }
        val homeState = ScreenContentState.HomeLoaded(
            data = HomeData(
                featuredCategory = CategoryItem(key = "Featured", name = "Избранное"),
                latestCategory = CategoryItem(key = "LatestVideos", name = "Новые видео"),
                featuredVideos = listOf(featured),
                latestVideos = latestVideos,
                vodCategory = CategoryItem(key = "VideoOnDemand", name = "Категории видео"),
                categories = categories,
            ),
            watchAllQueue = listOf(featured) + latestVideos,
        )

        composeRule.setContent {
            HomeCatalogContent(
                state = homeState,
                imageLoader = ImageLoader(),
                scrollToCategoriesTick = 0,
                onOpenPlayer = { _, _, _ -> },
                onOpenCategory = { _, _ -> },
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hero_primary").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("latest_playAll").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("latest_card_0").assertIsFocused()

        // Move right to card 2, step Down to categories row, then Up -> must return to card 2!
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("latest_card_2").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("cat_0").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("latest_card_2").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("latest_playAll").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("hero_primary").assertIsFocused()
    }

    @Test
    fun leafCategory_gridPreservesColumnOnDownAndUp() {
        val videos = fakeVideos("Leaf", 8)
        val leafState = ScreenContentState.LeafCategoryLoaded(
            category = CategoryItem(key = "VODReports", name = "Отчёты", type = "ondemand"),
            breadcrumb = listOf(BreadcrumbItem(null, "Главная")),
            videos = videos,
            totalCount = 8,
        )

        composeRule.setContent {
            LeafCategoryContent(
                state = leafState,
                imageLoader = ImageLoader(),
                onOpenPlayer = { _, _, _ -> },
                onLoadMore = {},
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("leaf_card_0").assertIsFocused()
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("leaf_card_1").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("leaf_card_5").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("leaf_card_1").assertIsFocused()
    }
}
