package pl.sergiuszmalcew.jwvideo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.sergiuszmalcew.jwvideo.ui.CatalogInitialTarget
import pl.sergiuszmalcew.jwvideo.ui.FocusSlot
import pl.sergiuszmalcew.jwvideo.ui.PlayerFocusTarget
import pl.sergiuszmalcew.jwvideo.ui.TvFocusLogic
import pl.sergiuszmalcew.jwvideo.ui.VerticalDirection

class TvFocusNavigationTest {

    @Test
    fun `topBar traverses sequentially left-to-right across gap when back is shown`() {
        val neighbors = TvFocusLogic.resolveLinearNeighbors(
            listOf(
                FocusSlot("back", enabled = true),
                FocusSlot("home", enabled = true),
                FocusSlot("latest", enabled = true),
                FocusSlot("categories", enabled = true),
                FocusSlot("quality", enabled = true),
                FocusSlot("language", enabled = true),
            ),
        )

        assertNull(neighbors["back"]?.left)
        assertEquals("home", neighbors["back"]?.right)
        assertEquals("back", neighbors["home"]?.left)
        assertEquals("latest", neighbors["home"]?.right)
        // Crosses the wide SpaceBetween gap between Категории and HD Авто cleanly
        assertEquals("quality", neighbors["categories"]?.right)
        assertEquals("categories", neighbors["quality"]?.left)
        assertEquals("language", neighbors["quality"]?.right)
        assertEquals("quality", neighbors["language"]?.left)
        assertNull(neighbors["language"]?.right)
    }

    @Test
    fun `topBar skips back slot cleanly on home screen`() {
        val neighbors = TvFocusLogic.resolveLinearNeighbors(
            listOf(
                FocusSlot("back", enabled = false),
                FocusSlot("home", enabled = true),
                FocusSlot("latest", enabled = true),
                FocusSlot("categories", enabled = true),
                FocusSlot("quality", enabled = true),
                FocusSlot("language", enabled = true),
            ),
        )

        assertNull(neighbors["back"])
        assertNull(neighbors["home"]?.left)
        assertEquals("latest", neighbors["home"]?.right)
        assertEquals("quality", neighbors["categories"]?.right)
        assertEquals("categories", neighbors["quality"]?.left)
    }

    @Test
    fun `player controls cross center gap sequentially with disabled prev cc and playlist`() {
        val neighbors = TvFocusLogic.resolveLinearNeighbors(
            listOf(
                FocusSlot("prev", enabled = false),
                FocusSlot("rew5", enabled = true),
                FocusSlot("playPause", enabled = true),
                FocusSlot("fwd15", enabled = true),
                FocusSlot("next", enabled = true),
                FocusSlot("mute", enabled = true),
                FocusSlot("cc", enabled = false),
                FocusSlot("speed", enabled = true),
                FocusSlot("quality", enabled = true),
                FocusSlot("language", enabled = true),
                FocusSlot("playlist", enabled = false),
            ),
        )

        // Left edge stops on rew5 when prev is disabled
        assertNull(neighbors["rew5"]?.left)
        assertEquals("playPause", neighbors["rew5"]?.right)
        // Crosses center gap between next and mute
        assertEquals("mute", neighbors["next"]?.right)
        assertEquals("next", neighbors["mute"]?.left)
        // Skips disabled CC button cleanly
        assertEquals("speed", neighbors["mute"]?.right)
        assertEquals("mute", neighbors["speed"]?.left)
        // Right edge stops on language when playlist is disabled
        assertEquals("language", neighbors["quality"]?.right)
        assertNull(neighbors["language"]?.right)
    }

    @Test
    fun `player controls connect directly from fwd15 to mute when next is disabled`() {
        val neighbors = TvFocusLogic.resolveLinearNeighbors(
            listOf(
                FocusSlot("prev", enabled = true),
                FocusSlot("rew5", enabled = true),
                FocusSlot("playPause", enabled = true),
                FocusSlot("fwd15", enabled = true),
                FocusSlot("next", enabled = false),
                FocusSlot("mute", enabled = true),
                FocusSlot("cc", enabled = true),
                FocusSlot("speed", enabled = true),
                FocusSlot("quality", enabled = true),
                FocusSlot("language", enabled = true),
                FocusSlot("playlist", enabled = true),
            ),
        )

        assertEquals("mute", neighbors["fwd15"]?.right)
        assertEquals("fwd15", neighbors["mute"]?.left)
        assertEquals("playlist", neighbors["language"]?.right)
        assertNull(neighbors["playlist"]?.right)
    }

    @Test
    fun `container category picks initial focus inside content not top bar`() {
        // Container like "Наша организация" with video rails only
        assertEquals(
            CatalogInitialTarget.FIRST_RAIL_VIDEO,
            TvFocusLogic.resolveContainerInitialTarget(
                hasFeaturedHero = false,
                hasNestedContainers = false,
                hasRailVideos = true,
                hasHeaderActions = true,
            ),
        )
        // Container with featured hero banner
        assertEquals(
            CatalogInitialTarget.HERO_PRIMARY,
            TvFocusLogic.resolveContainerInitialTarget(
                hasFeaturedHero = true,
                hasNestedContainers = true,
                hasRailVideos = true,
                hasHeaderActions = true,
            ),
        )
        // Container with nested subsections only
        assertEquals(
            CatalogInitialTarget.FIRST_NESTED_CATEGORY,
            TvFocusLogic.resolveContainerInitialTarget(
                hasFeaturedHero = false,
                hasNestedContainers = true,
                hasRailVideos = true,
                hasHeaderActions = true,
            ),
        )
    }

    @Test
    fun `leaf category prioritizes first video card then header actions`() {
        assertEquals(
            CatalogInitialTarget.FIRST_LEAF_VIDEO,
            TvFocusLogic.resolveLeafInitialTarget(hasVideos = true, hasHeaderActions = true),
        )
        assertEquals(
            CatalogInitialTarget.HEADER_PLAY_ALL,
            TvFocusLogic.resolveLeafInitialTarget(hasVideos = false, hasHeaderActions = true),
        )
        assertEquals(
            CatalogInitialTarget.NONE,
            TvFocusLogic.resolveLeafInitialTarget(hasVideos = false, hasHeaderActions = false),
        )
    }

    @Test
    fun `player focus state machine resolves deterministic target`() {
        assertEquals(
            PlayerFocusTarget.ERROR_RETRY,
            TvFocusLogic.resolvePlayerFocusTarget(hasError = true, hasDrawer = true, hudVisible = true),
        )
        assertEquals(
            PlayerFocusTarget.DRAWER_ITEM,
            TvFocusLogic.resolvePlayerFocusTarget(hasError = false, hasDrawer = true, hudVisible = true),
        )
        assertEquals(
            PlayerFocusTarget.HUD_PLAY_PAUSE,
            TvFocusLogic.resolvePlayerFocusTarget(hasError = false, hasDrawer = false, hudVisible = true),
        )
        assertEquals(
            PlayerFocusTarget.HIDDEN_HUD_SINK,
            TvFocusLogic.resolvePlayerFocusTarget(hasError = false, hasDrawer = false, hudVisible = false),
        )
    }

    @Test
    fun `vertical section stepping traverses sequentially without skipping rows`() {
        val sections = listOf(
            listOf("top_back", "top_home", "top_latest", "top_categories"),
            listOf("header_play_all", "header_shuffle"),
            listOf("rail1_card0", "rail1_card1", "rail1_card2"),
            listOf("rail2_card0", "rail2_card1"),
        )

        // Down from TopBar hits header actions, then rail 1, then rail 2 (never skipping!)
        val s1 = TvFocusLogic.resolveVerticalSectionTarget(sections, 0, 1, VerticalDirection.DOWN)
        assertEquals("header_shuffle", s1)
        val s2 = TvFocusLogic.resolveVerticalSectionTarget(sections, 1, 1, VerticalDirection.DOWN)
        assertEquals("rail1_card1", s2)
        val s3 = TvFocusLogic.resolveVerticalSectionTarget(sections, 2, 2, VerticalDirection.DOWN)
        assertEquals("rail2_card1", s3)
        assertNull(TvFocusLogic.resolveVerticalSectionTarget(sections, 3, 0, VerticalDirection.DOWN))

        // Up returns cleanly step-by-step
        assertEquals("rail1_card1", TvFocusLogic.resolveVerticalSectionTarget(sections, 3, 1, VerticalDirection.UP))
        assertEquals("header_shuffle", TvFocusLogic.resolveVerticalSectionTarget(sections, 2, 1, VerticalDirection.UP))
        assertEquals("top_home", TvFocusLogic.resolveVerticalSectionTarget(sections, 1, 1, VerticalDirection.UP))
        assertNull(TvFocusLogic.resolveVerticalSectionTarget(sections, 0, 1, VerticalDirection.UP))
    }
}
