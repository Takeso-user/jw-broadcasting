package pl.sergiuszmalcew.jwvideo.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties

data class FocusSlot(
    val id: String,
    val enabled: Boolean = true,
)

data class LinearNeighbors(
    val left: String?,
    val right: String?,
)

enum class VerticalDirection {
    UP,
    DOWN,
}

enum class CatalogInitialTarget {
    HERO_PRIMARY,
    FIRST_NESTED_CATEGORY,
    FIRST_RAIL_VIDEO,
    HEADER_PLAY_ALL,
    FIRST_LEAF_VIDEO,
    NONE,
}

enum class PlayerFocusTarget {
    ERROR_RETRY,
    DRAWER_ITEM,
    HUD_PLAY_PAUSE,
    HIDDEN_HUD_SINK,
}

object TvFocusLogic {
    /**
     * Resolves sequential Left/Right neighbor IDs across [slots], skipping disabled items
     * and clamping outer edges to null so D-Pad focus stays cleanly within the row.
     */
    fun resolveLinearNeighbors(slots: List<FocusSlot>): Map<String, LinearNeighbors> {
        val enabledIds = slots.filter { it.enabled }.map { it.id }
        val result = LinkedHashMap<String, LinearNeighbors>(enabledIds.size)
        for (i in enabledIds.indices) {
            result[enabledIds[i]] = LinearNeighbors(
                left = enabledIds.getOrNull(i - 1),
                right = enabledIds.getOrNull(i + 1),
            )
        }
        return result
    }

    /**
     * Resolves vertical section-to-section stepping across non-empty rows/rails/sections
     * so Up/Down never skips intermediate rows.
     */
    fun resolveVerticalSectionTarget(
        sections: List<List<String>>,
        fromSectionIdx: Int,
        fromItemIdx: Int,
        direction: VerticalDirection,
    ): String? {
        if (sections.isEmpty() || fromSectionIdx !in sections.indices) return null
        val step = if (direction == VerticalDirection.DOWN) 1 else -1
        var idx = fromSectionIdx + step
        while (idx in sections.indices) {
            val targetSection = sections[idx]
            if (targetSection.isNotEmpty()) {
                val clamped = fromItemIdx.coerceIn(0, targetSection.lastIndex)
                return targetSection[clamped]
            }
            idx += step
        }
        return null
    }

    fun resolveContainerInitialTarget(
        hasFeaturedHero: Boolean,
        hasNestedContainers: Boolean,
        hasRailVideos: Boolean,
        hasHeaderActions: Boolean,
    ): CatalogInitialTarget {
        return when {
            hasFeaturedHero -> CatalogInitialTarget.HERO_PRIMARY
            hasNestedContainers -> CatalogInitialTarget.FIRST_NESTED_CATEGORY
            hasRailVideos -> CatalogInitialTarget.FIRST_RAIL_VIDEO
            hasHeaderActions -> CatalogInitialTarget.HEADER_PLAY_ALL
            else -> CatalogInitialTarget.NONE
        }
    }

    fun resolveLeafInitialTarget(
        hasVideos: Boolean,
        hasHeaderActions: Boolean,
    ): CatalogInitialTarget {
        return when {
            hasVideos -> CatalogInitialTarget.FIRST_LEAF_VIDEO
            hasHeaderActions -> CatalogInitialTarget.HEADER_PLAY_ALL
            else -> CatalogInitialTarget.NONE
        }
    }

    fun resolvePlayerFocusTarget(
        hasError: Boolean,
        hasDrawer: Boolean,
        hudVisible: Boolean,
    ): PlayerFocusTarget {
        return when {
            hasError -> PlayerFocusTarget.ERROR_RETRY
            hasDrawer -> PlayerFocusTarget.DRAWER_ITEM
            hudVisible -> PlayerFocusTarget.HUD_PLAY_PAUSE
            else -> PlayerFocusTarget.HIDDEN_HUD_SINK
        }
    }

    /**
     * Picks an attached item index inside a horizontally scrolled rail so pressing Down from
     * any rail header button always lands on a composed card even when card 0 is scrolled away.
     */
    fun resolveRailEntryIndex(
        visibleIndices: List<Int>,
        totalItems: Int,
        lastFocusedIndex: Int,
    ): Int {
        if (totalItems <= 0) return -1
        val validVisible = visibleIndices.filter { it in 0 until totalItems }
        if (lastFocusedIndex in validVisible) return lastFocusedIndex
        if (validVisible.isNotEmpty()) return validVisible.first()
        return 0
    }

    /**
     * Picks an attached item index inside a vertically scrolled list (drawer/modal) so
     * initial focus lands on the selected item even when it starts off-screen, and after
     * scrolling the entry requester always remains attached to a composed visible row.
     */
    fun resolveVerticalListEntryIndex(
        visibleIndices: List<Int>,
        totalItems: Int,
        lastFocusedIndex: Int,
    ): Int {
        if (totalItems <= 0) return -1
        val clampedTarget = lastFocusedIndex.coerceIn(0, totalItems - 1)
        val validVisible = visibleIndices.filter { it in 0 until totalItems }
        if (validVisible.isEmpty()) return clampedTarget
        if (clampedTarget in validVisible) return clampedTarget
        return validVisible.first()
    }

    /**
     * Breadth-first reachability check over D-Pad navigation edges (UP/DOWN/LEFT/RIGHT)
     * to verify every focusable element on a screen can be reached from [startId].
     */
    fun findReachableFocusNodes(
        startId: String,
        graph: Map<String, Map<String, String>>,
    ): Set<String> {
        if (startId !in graph) return emptySet()
        val visited = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        visited.add(startId)
        queue.add(startId)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val edges = graph[cur].orEmpty()
            for (next in edges.values) {
                if (next !in visited) {
                    visited.add(next)
                    queue.add(next)
                }
            }
        }
        return visited
    }
}

/**
 * Blocks focus from entering an obscured background container without ever setting
 * `canFocus = true` (which in Compose propagates into LazyColumn/LazyRow scroll containers
 * and turns them into focusable black holes).
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.blockFocusWhen(blocked: Boolean): Modifier =
    this
        .focusProperties {
            if (blocked) {
                canFocus = false
                onEnter = { cancelFocusChange() }
            }
        }
        .focusGroup()

/**
 * Applies explicit sequential D-Pad Left/Right (and optional Up/Down) neighbors,
 * cancelling overshoot past row ends so focus never jumps unexpectedly across gaps.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.linearFocusOrder(
    left: FocusRequester?,
    right: FocusRequester?,
    up: FocusRequester? = null,
    down: FocusRequester? = null,
    blockLeftEdge: Boolean = true,
    blockRightEdge: Boolean = true,
): Modifier = focusProperties {
    if (left != null) {
        this.left = left
    } else if (blockLeftEdge) {
        this.left = FocusRequester.Cancel
    }
    if (right != null) {
        this.right = right
    } else if (blockRightEdge) {
        this.right = FocusRequester.Cancel
    }
    if (up != null) {
        this.up = up
    }
    if (down != null) {
        this.down = down
    }
}

fun buildLinearFocusMap(
    entries: List<Pair<String, Boolean>>,
): Pair<Map<String, FocusRequester>, Map<String, LinearNeighbors>> {
    val requesters = entries.associate { (id, _) -> id to FocusRequester() }
    val neighbors = TvFocusLogic.resolveLinearNeighbors(
        entries.map { (id, enabled) -> FocusSlot(id, enabled) },
    )
    return requesters to neighbors
}

/**
 * Tracks which LazyColumn sections are currently composed so explicit up/down
 * FocusRequesters never point to detached/recycled items.
 */
class FocusAttachmentTracker {
    private val attached = mutableStateMapOf<String, Boolean>()

    fun isAttached(id: String): Boolean = attached[id] == true

    fun markAttached(id: String, value: Boolean) {
        if (value) {
            attached[id] = true
        } else {
            attached.remove(id)
        }
    }
}

@Composable
fun TrackFocusAttachment(
    tracker: FocusAttachmentTracker,
    id: String,
) {
    DisposableEffect(tracker, id) {
        tracker.markAttached(id, true)
        onDispose { tracker.markAttached(id, false) }
    }
}
