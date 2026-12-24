package pl.sergiuszmalcew.jwvideo

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.sergiuszmalcew.jwvideo.data.CategoryItem
import pl.sergiuszmalcew.jwvideo.data.DEFAULT_QUALITY_OPTIONS
import pl.sergiuszmalcew.jwvideo.data.ImageLoader
import pl.sergiuszmalcew.jwvideo.data.LanguageItem
import pl.sergiuszmalcew.jwvideo.data.MediaFile
import pl.sergiuszmalcew.jwvideo.data.MediaItem
import pl.sergiuszmalcew.jwvideo.data.sortLanguagesWithPopular
import pl.sergiuszmalcew.jwvideo.ui.ActiveModal
import pl.sergiuszmalcew.jwvideo.ui.BreadcrumbItem
import pl.sergiuszmalcew.jwvideo.ui.CategoryRail
import pl.sergiuszmalcew.jwvideo.ui.ContainerCategoryContent
import pl.sergiuszmalcew.jwvideo.ui.LeafCategoryContent
import pl.sergiuszmalcew.jwvideo.ui.PlayerDrawer
import pl.sergiuszmalcew.jwvideo.ui.PlayerDrawerOverlay
import pl.sergiuszmalcew.jwvideo.ui.PlayerLogic
import pl.sergiuszmalcew.jwvideo.ui.ScreenContentState
import pl.sergiuszmalcew.jwvideo.ui.TvModalHost

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AllListsNavigationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fakeMedia(id: String, title: String) = MediaItem(
        guid = id,
        languageAgnosticNaturalKey = id,
        naturalKey = id,
        title = title,
        duration = 185.0,
        durationFormattedHHMM = "3:05",
    )

    private fun fakeVideos(prefix: String, count: Int): List<MediaItem> =
        (0 until count).map { i -> fakeMedia("${prefix}_$i", "$prefix Video $i") }

    private fun fakeStreams(): List<MediaFile> = listOf(
        MediaFile(label = "1080p", frameWidth = 1920, frameHeight = 1080, bitRate = 4500.0, progressiveDownloadURL = "https://example.invalid/1080.mp4"),
        MediaFile(label = "720p", frameWidth = 1280, frameHeight = 720, bitRate = 2500.0, progressiveDownloadURL = "https://example.invalid/720.mp4"),
        MediaFile(label = "480p", frameWidth = 854, frameHeight = 480, bitRate = 1200.0, progressiveDownloadURL = "https://example.invalid/480.mp4"),
        MediaFile(label = "360p", frameWidth = 640, frameHeight = 360, bitRate = 700.0, progressiveDownloadURL = "https://example.invalid/360.mp4"),
    )

    private fun fakeLanguages(count: Int): List<LanguageItem> =
        (0 until count).map { idx ->
            val padded = idx.toString().padStart(2, '0')
            LanguageItem(
                code = "L$padded",
                name = "Language $padded",
                vernacular = "Native $padded",
                locale = "l$padded",
            )
        }

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput {
            pressKey(key)
        }
        composeRule.waitForIdle()
    }

    private fun waitForFocus(tag: String) {
        composeRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeRule.onNodeWithTag(tag)
                    .fetchSemanticsNode()
                    .config
                    .getOrElseNullable(SemanticsProperties.Focused) { false } == true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(tag).assertIsFocused()
    }

    @Test
    fun playerDrawer_playlist_71Items_selectedAtIndex22_focusesNavigatesAndSelects() {
        val playlist = fakeVideos("Track", 71)
        var selectedTrack: Int? = null

        composeRule.setContent {
            PlayerDrawerOverlay(
                drawer = PlayerDrawer.PLAYLIST,
                streams = fakeStreams(),
                preferredQuality = "auto",
                playbackRate = 1.0f,
                languages = emptyList(),
                availableLanguageCodes = null,
                currentLangCode = "R",
                playlist = playlist,
                currentIndex = 22,
                imageLoader = ImageLoader(),
                onSelectQuality = { _, _ -> },
                onSelectSpeed = {},
                onSelectLanguage = {},
                onSelectTrack = { selectedTrack = it },
                onDismiss = {},
            )
        }

        // Exact scenario from screenshot: 23 / 71 starts off-screen and must immediately gain D-Pad focus
        waitForFocus("drawer_playlist_22")

        // Left / Right must stay contained inside the item (never escape to scrim)
        press(Key.DirectionLeft)
        composeRule.onNodeWithTag("drawer_playlist_22").assertIsFocused()
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("drawer_playlist_22").assertIsFocused()

        // Down -> 23 -> Up -> 22 -> Down -> 23 -> select
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_playlist_23").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_playlist_22").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_playlist_23").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(23, selectedTrack)
    }

    @Test
    fun playerDrawer_playlist_index0_navigatesToCloseButtonAndBack() {
        val playlist = fakeVideos("Track", 12)

        composeRule.setContent {
            PlayerDrawerOverlay(
                drawer = PlayerDrawer.PLAYLIST,
                streams = fakeStreams(),
                preferredQuality = "auto",
                playbackRate = 1.0f,
                languages = emptyList(),
                availableLanguageCodes = null,
                currentLangCode = "R",
                playlist = playlist,
                currentIndex = 0,
                imageLoader = ImageLoader(),
                onSelectQuality = { _, _ -> },
                onSelectSpeed = {},
                onSelectLanguage = {},
                onSelectTrack = {},
                onDismiss = {},
            )
        }

        waitForFocus("drawer_playlist_0")
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_close").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_playlist_0").assertIsFocused()
    }

    @Test
    fun playerDrawer_language_60Items_selectedAtIndex35_focusesNavigatesAndSelects() {
        val langs = fakeLanguages(60)
        val ordered = sortLanguagesWithPopular(langs).all
        val targetIdx = 35
        val targetLang = ordered[targetIdx]
        val nextLang = ordered[targetIdx + 1]
        var selectedLang: LanguageItem? = null

        composeRule.setContent {
            PlayerDrawerOverlay(
                drawer = PlayerDrawer.LANGUAGE,
                streams = fakeStreams(),
                preferredQuality = "auto",
                playbackRate = 1.0f,
                languages = langs,
                availableLanguageCodes = langs.map { it.code }.toSet(),
                currentLangCode = targetLang.code,
                playlist = emptyList(),
                currentIndex = 0,
                imageLoader = ImageLoader(),
                onSelectQuality = { _, _ -> },
                onSelectSpeed = {},
                onSelectLanguage = { selectedLang = it },
                onSelectTrack = {},
                onDismiss = {},
            )
        }

        waitForFocus("drawer_lang_$targetIdx")
        press(Key.DirectionLeft)
        composeRule.onNodeWithTag("drawer_lang_$targetIdx").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_lang_${targetIdx + 1}").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_lang_$targetIdx").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_lang_${targetIdx + 1}").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(nextLang.code, selectedLang?.code)
    }

    @Test
    fun playerDrawer_quality_allOptionsNavigableAndSelectable() {
        val streams = fakeStreams()
        var selectedQuality: String? = null

        composeRule.setContent {
            PlayerDrawerOverlay(
                drawer = PlayerDrawer.QUALITY,
                streams = streams,
                preferredQuality = "360p",
                playbackRate = 1.0f,
                languages = emptyList(),
                availableLanguageCodes = null,
                currentLangCode = "R",
                playlist = emptyList(),
                currentIndex = 0,
                imageLoader = ImageLoader(),
                onSelectQuality = { q, _ -> selectedQuality = q },
                onSelectSpeed = {},
                onSelectLanguage = {},
                onSelectTrack = {},
                onDismiss = {},
            )
        }

        waitForFocus("drawer_quality_4")
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_quality_4").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_quality_3").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_quality_2").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_quality_1").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_quality_0").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_close").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_quality_0").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("auto", selectedQuality)
    }

    @Test
    fun playerDrawer_speed_allOptionsNavigableAndSelectable() {
        var selectedSpeed: Float? = null
        val lastIdx = PlayerLogic.SPEEDS.lastIndex

        composeRule.setContent {
            PlayerDrawerOverlay(
                drawer = PlayerDrawer.SPEED,
                streams = fakeStreams(),
                preferredQuality = "auto",
                playbackRate = PlayerLogic.SPEEDS[lastIdx],
                languages = emptyList(),
                availableLanguageCodes = null,
                currentLangCode = "R",
                playlist = emptyList(),
                currentIndex = 0,
                imageLoader = ImageLoader(),
                onSelectQuality = { _, _ -> },
                onSelectSpeed = { selectedSpeed = it },
                onSelectLanguage = {},
                onSelectTrack = {},
                onDismiss = {},
            )
        }

        waitForFocus("drawer_speed_$lastIdx")
        for (idx in lastIdx - 1 downTo 0) {
            press(Key.DirectionUp)
            composeRule.onNodeWithTag("drawer_speed_$idx").assertIsFocused()
        }
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("drawer_close").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_speed_0").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("drawer_speed_1").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(PlayerLogic.SPEEDS[1], selectedSpeed)
    }

    @Test
    fun modal_language_60Items_selectedOffScreen_focusesNavigatesAndSelects() {
        val langs = fakeLanguages(60)
        val ordered = sortLanguagesWithPopular(langs).all
        val targetIdx = 35
        val targetLang = ordered[targetIdx]
        val nextLang = ordered[targetIdx + 1]
        var selectedCode: String? = null

        composeRule.setContent {
            TvModalHost(
                activeModal = ActiveModal.LANGUAGE,
                currentQuality = "auto",
                currentLangCode = targetLang.code,
                languages = langs,
                onSelectQuality = {},
                onSelectLanguage = { selectedCode = it },
                onExitApp = {},
                onDismiss = {},
            )
        }

        waitForFocus("modal_lang_$targetIdx")
        press(Key.DirectionLeft)
        composeRule.onNodeWithTag("modal_lang_$targetIdx").assertIsFocused()
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("modal_lang_$targetIdx").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("modal_lang_${targetIdx + 1}").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("modal_lang_$targetIdx").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("modal_lang_${targetIdx + 1}").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(nextLang.code, selectedCode)
    }

    @Test
    fun modal_language_topToSearchAndCloseAndBack() {
        val langs = fakeLanguages(20)
        val ordered = sortLanguagesWithPopular(langs).all

        composeRule.setContent {
            TvModalHost(
                activeModal = ActiveModal.LANGUAGE,
                currentQuality = "auto",
                currentLangCode = ordered[0].code,
                languages = langs,
                onSelectQuality = {},
                onSelectLanguage = {},
                onExitApp = {},
                onDismiss = {},
            )
        }

        waitForFocus("modal_lang_0")
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("modal_lang_search").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("modal_close").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("modal_lang_search").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("modal_lang_0").assertIsFocused()
    }

    @Test
    fun modal_quality_allOptionsNavigableAndSelectable() {
        val lastIdx = DEFAULT_QUALITY_OPTIONS.lastIndex
        val lastValue = DEFAULT_QUALITY_OPTIONS[lastIdx].value
        var selectedQuality: String? = null

        composeRule.setContent {
            TvModalHost(
                activeModal = ActiveModal.QUALITY,
                currentQuality = lastValue,
                currentLangCode = "R",
                languages = emptyList(),
                onSelectQuality = { selectedQuality = it },
                onSelectLanguage = {},
                onExitApp = {},
                onDismiss = {},
            )
        }

        waitForFocus("modal_quality_$lastIdx")
        for (idx in lastIdx - 1 downTo 0) {
            press(Key.DirectionUp)
            composeRule.onNodeWithTag("modal_quality_$idx").assertIsFocused()
        }
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("modal_close").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("modal_quality_0").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("auto", selectedQuality)
    }

    @Test
    fun modal_exit_navigatesBetweenCancelConfirmAndClose() {
        composeRule.setContent {
            TvModalHost(
                activeModal = ActiveModal.EXIT,
                currentQuality = "auto",
                currentLangCode = "R",
                languages = emptyList(),
                onSelectQuality = {},
                onSelectLanguage = {},
                onExitApp = {},
                onDismiss = {},
            )
        }

        waitForFocus("modal_exit_cancel")
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("modal_exit_confirm").assertIsFocused()
        press(Key.DirectionLeft)
        composeRule.onNodeWithTag("modal_exit_cancel").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithTag("modal_close").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("modal_exit_cancel").assertIsFocused()
    }

    @Test
    fun containerCategory_multiRowNestedCategoriesAndRails_upFromRailLandsOnLastNestedRow() {
        val nested = (0 until 8).map { idx ->
            CategoryItem(key = "sub_$idx", name = "Раздел $idx", type = "container")
        }
        val rail0Videos = fakeVideos("RailA", 8)
        val rail1Videos = fakeVideos("RailB", 8)
        val containerState = ScreenContentState.ContainerCategoryLoaded(
            category = CategoryItem(
                key = "VODParent",
                name = "Родительская категория",
                type = "container",
            ),
            breadcrumb = listOf(BreadcrumbItem(null, "Главная")),
            featuredSubCategory = null,
            featuredVideos = emptyList(),
            nestedContainers = nested,
            rails = listOf(
                CategoryRail(id = "r0", key = "R0", title = "Подборка 1", videos = rail0Videos),
                CategoryRail(id = "r1", key = "R1", title = "Подборка 2", videos = rail1Videos),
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

        waitForFocus("nested_cat_0")
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("nested_cat_4").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("rail_0_playAll").assertIsFocused()
        press(Key.DirectionUp)
        // Must return to row 1 (nested_cat_4), NOT row 0 (nested_cat_0)!
        composeRule.onNodeWithTag("nested_cat_4").assertIsFocused()
    }

    @Test
    fun leafCategory_gridWithLoadMore_reachesLoadMoreActivatesAndReturnsUp() {
        val videos = fakeVideos("Leaf", 8)
        var loadMoreClicked = false
        val leafState = ScreenContentState.LeafCategoryLoaded(
            category = CategoryItem(key = "VODLeaf", name = "Список видео", type = "ondemand"),
            breadcrumb = listOf(BreadcrumbItem(null, "Главная")),
            videos = videos,
            totalCount = 24,
        )

        composeRule.setContent {
            LeafCategoryContent(
                state = leafState,
                imageLoader = ImageLoader(),
                onOpenPlayer = { _, _, _ -> },
                onLoadMore = { loadMoreClicked = true },
            )
        }

        waitForFocus("leaf_card_0")
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("leaf_card_4").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("leaf_load_more").assertIsFocused()
        press(Key.DirectionCenter)
        assertTrue("Expected onLoadMore to be invoked", loadMoreClicked)
        press(Key.DirectionUp)
        // Load-more button is horizontally centered, so Up should return to a card in row 1 (4..7)
        val returnedToRow1 = (4..7).any { idx ->
            runCatching {
                composeRule.onNodeWithTag("leaf_card_$idx")
                    .fetchSemanticsNode()
                    .config
                    .getOrElseNullable(SemanticsProperties.Focused) { false } == true
            }.getOrDefault(false)
        }
        assertTrue("Expected Up from leaf_load_more to focus row 1 (leaf_card_4..7)", returnedToRow1)
    }
}
