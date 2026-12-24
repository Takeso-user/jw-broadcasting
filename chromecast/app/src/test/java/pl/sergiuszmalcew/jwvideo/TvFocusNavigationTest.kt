package pl.sergiuszmalcew.jwvideo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `rail entry index stays on composed visible card when card 0 scrolls off-screen`() {
        // Initial load: card 0 visible & previously focused -> 0
        assertEquals(
            0,
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = listOf(0, 1, 2, 3),
                totalItems = 10,
                lastFocusedIndex = 0,
            ),
        )

        // Scrolled horizontally past card 0 (visible indices [2, 3, 4, 5]), lastFocused=0 recycled -> pick first visible (2)
        assertEquals(
            2,
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = listOf(2, 3, 4, 5),
                totalItems = 10,
                lastFocusedIndex = 0,
            ),
        )

        // Last focused card 4 is still visible -> return to card 4
        assertEquals(
            4,
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = listOf(2, 3, 4, 5),
                totalItems = 10,
                lastFocusedIndex = 4,
            ),
        )

        // Scrolled all the way to the SeeAll card (index 10 of 11 total items) -> stays attached on 10
        assertEquals(
            10,
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = listOf(7, 8, 9, 10),
                totalItems = 11,
                lastFocusedIndex = 10,
            ),
        )

        // Empty visible list during initial pre-layout frame -> safe fallback 0
        assertEquals(
            0,
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = emptyList(),
                totalItems = 5,
                lastFocusedIndex = 2,
            ),
        )

        // Empty rail -> -1
        assertEquals(
            -1,
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = emptyList(),
                totalItems = 0,
                lastFocusedIndex = 0,
            ),
        )
    }

    @Test
    fun `vertical list entry index targets offscreen selected item before layout and clamps after scroll`() {
        // Pre-layout empty visible list with selected track 22 of 71 -> immediately target 22
        assertEquals(
            22,
            TvFocusLogic.resolveVerticalListEntryIndex(
                visibleIndices = emptyList(),
                totalItems = 71,
                lastFocusedIndex = 22,
            ),
        )

        // Out-of-bounds target clamps to last item
        assertEquals(
            9,
            TvFocusLogic.resolveVerticalListEntryIndex(
                visibleIndices = emptyList(),
                totalItems = 10,
                lastFocusedIndex = 99,
            ),
        )

        // Selected item visible -> stays on exact selected item
        assertEquals(
            22,
            TvFocusLogic.resolveVerticalListEntryIndex(
                visibleIndices = listOf(20, 21, 22, 23, 24, 25, 26),
                totalItems = 71,
                lastFocusedIndex = 22,
            ),
        )

        // Last focused item scrolled off-screen -> falls back to first visible composed item
        assertEquals(
            0,
            TvFocusLogic.resolveVerticalListEntryIndex(
                visibleIndices = listOf(0, 1, 2, 3, 4, 5, 6),
                totalItems = 71,
                lastFocusedIndex = 22,
            ),
        )

        // Empty list -> -1
        assertEquals(
            -1,
            TvFocusLogic.resolveVerticalListEntryIndex(
                visibleIndices = emptyList(),
                totalItems = 0,
                lastFocusedIndex = 0,
            ),
        )
    }

    @Test
    fun `home screen reaches every TopBar, Hero, Latest, and Category node via D-Pad`() {
        val topIds = listOf("top_home", "top_latest", "top_categories", "top_quality", "top_language")
        val heroIds = listOf("hero_primary", "hero_secondary")
        val latestHdrIds = listOf("latest_playAll", "latest_shuffle", "latest_seeAll")
        val latestCardIds = listOf("latest_0", "latest_1", "latest_2", "latest_seeAllCard")
        val catRow0 = listOf("cat_0", "cat_1", "cat_2", "cat_3")
        val catRow1 = listOf("cat_4", "cat_5")

        val graph = buildScreenFocusGraph(
            rows = listOf(topIds, heroIds, latestHdrIds, latestCardIds, catRow0, catRow1),
            railHeaderAndEntryPairs = listOf(latestHdrIds to "latest_0"),
        )
        val allExpected = (topIds + heroIds + latestHdrIds + latestCardIds + catRow0 + catRow1).toSet()
        val reachable = TvFocusLogic.findReachableFocusNodes("hero_primary", graph)
        assertEquals(allExpected, reachable)
    }

    @Test
    fun `container category Nasha Organizatsiya reaches all buttons and scrolled rail cards via D-Pad`() {
        val topIds = listOf("top_back", "top_home", "top_latest", "top_categories", "top_quality", "top_language")
        val headerIds = listOf("hdr_playAll", "hdr_shuffle")
        val rail1HdrIds = listOf("r1_playAll", "r1_shuffle", "r1_seeAll")
        val rail1CardsVisibleAfterScroll = listOf("r1_card2", "r1_card3", "r1_card4", "r1_seeAllCard")
        val rail2HdrIds = listOf("r2_playAll", "r2_shuffle", "r2_seeAll")
        val rail2Cards = listOf("r2_card0", "r2_card1", "r2_card2", "r2_seeAllCard")

        val entryR1 = rail1CardsVisibleAfterScroll[
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = listOf(0, 1, 2, 3),
                totalItems = rail1CardsVisibleAfterScroll.size,
                lastFocusedIndex = 0,
            ),
        ]
        val entryR2 = rail2Cards[
            TvFocusLogic.resolveRailEntryIndex(
                visibleIndices = listOf(0, 1, 2, 3),
                totalItems = rail2Cards.size,
                lastFocusedIndex = 0,
            ),
        ]

        val graph = buildScreenFocusGraph(
            rows = listOf(topIds, headerIds, rail1HdrIds, rail1CardsVisibleAfterScroll, rail2HdrIds, rail2Cards),
            railHeaderAndEntryPairs = listOf(
                rail1HdrIds to entryR1,
                rail2HdrIds to entryR2,
            ),
        )
        val allExpected = (topIds + headerIds + rail1HdrIds + rail1CardsVisibleAfterScroll + rail2HdrIds + rail2Cards).toSet()
        val reachable = TvFocusLogic.findReachableFocusNodes(entryR1, graph)
        assertEquals(allExpected, reachable)
    }

    @Test
    fun `leaf category reaches all header actions, grid cards, and load more button`() {
        val topIds = listOf("top_back", "top_home", "top_latest", "top_categories", "top_quality", "top_language")
        val headerIds = listOf("hdr_playAll", "hdr_shuffle")
        val row0 = listOf("v_0", "v_1", "v_2", "v_3")
        val row1 = listOf("v_4", "v_5")
        val loadMore = listOf("load_more")

        val graph = buildScreenFocusGraph(rows = listOf(topIds, headerIds, row0, row1, loadMore))
        val allExpected = (topIds + headerIds + row0 + row1 + loadMore).toSet()
        val reachable = TvFocusLogic.findReachableFocusNodes("v_0", graph)
        assertEquals(allExpected, reachable)
    }

    @Test
    fun `player HUD reaches every enabled control button across gap plus timeline and back`() {
        for (allEnabled in listOf(true, false)) {
            val ctrlSlots = listOf(
                FocusSlot("prev", allEnabled),
                FocusSlot("rew5", true),
                FocusSlot("playPause", true),
                FocusSlot("fwd15", true),
                FocusSlot("next", allEnabled),
                FocusSlot("mute", true),
                FocusSlot("cc", allEnabled),
                FocusSlot("speed", true),
                FocusSlot("quality", true),
                FocusSlot("language", true),
                FocusSlot("playlist", allEnabled),
            )
            val enabledCtrls = ctrlSlots.filter { it.enabled }.map { it.id }
            val neighbors = TvFocusLogic.resolveLinearNeighbors(ctrlSlots)

            val graph = mutableMapOf<String, MutableMap<String, String>>()
            graph["back"] = mutableMapOf("DOWN" to "timeline")
            graph["timeline"] = mutableMapOf("UP" to "back", "DOWN" to "playPause")
            for (id in enabledCtrls) {
                val n = neighbors.getValue(id)
                val edges = mutableMapOf("UP" to "timeline")
                n.left?.let { edges["LEFT"] = it }
                n.right?.let { edges["RIGHT"] = it }
                graph[id] = edges
            }

            val expected = (listOf("back", "timeline") + enabledCtrls).toSet()
            val reachable = TvFocusLogic.findReachableFocusNodes("playPause", graph)
            assertEquals(expected, reachable)
            assertTrue("Expected at least 7 enabled player controls", enabledCtrls.size >= 7)
        }
    }

    private fun buildScreenFocusGraph(
        rows: List<List<String>>,
        railHeaderAndEntryPairs: List<Pair<List<String>, String>> = emptyList(),
    ): Map<String, Map<String, String>> {
        val railEntryByHeader = mutableMapOf<String, String>()
        for ((hdrIds, entryCard) in railHeaderAndEntryPairs) {
            for (hdrId in hdrIds) {
                railEntryByHeader[hdrId] = entryCard
            }
        }

        val graph = LinkedHashMap<String, MutableMap<String, String>>()
        for (rIdx in rows.indices) {
            val row = rows[rIdx]
            val neighbors = TvFocusLogic.resolveLinearNeighbors(row.map { FocusSlot(it, enabled = true) })
            for (cIdx in row.indices) {
                val id = row[cIdx]
                val edges = LinkedHashMap<String, String>()
                val n = neighbors[id]
                n?.left?.let { edges["LEFT"] = it }
                n?.right?.let { edges["RIGHT"] = it }

                // Vertical Up
                val upTarget = TvFocusLogic.resolveVerticalSectionTarget(rows, rIdx, cIdx, VerticalDirection.UP)
                if (upTarget != null) edges["UP"] = upTarget

                // Vertical Down: explicit rail entry takes priority for rail header buttons
                val downTarget = railEntryByHeader[id]
                    ?: TvFocusLogic.resolveVerticalSectionTarget(rows, rIdx, cIdx, VerticalDirection.DOWN)
                if (downTarget != null) edges["DOWN"] = downTarget

                graph[id] = edges
            }
        }
        return graph
    }
}
