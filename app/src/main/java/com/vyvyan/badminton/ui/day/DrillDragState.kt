package com.vyvyan.badminton.ui.day

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vyvyan.badminton.domain.model.PlannedDrill
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Key of a drill row in the Day Detail list. Prefixed, because trainee rows share the list. */
fun drillKey(drillId: Long) = "drill-$drillId"

// How close to the list's edge the dragged row starts scrolling it, and how fast (per frame).
private const val AUTO_SCROLL_EDGE_PX = 120f
private const val AUTO_SCROLL_STEP_PX = 12f

/**
 * Drag-to-reorder for the drill rows of a LazyColumn. While a drag runs, [drills] is a local copy in the
 * new order, and the database is written only on drop, through [onDrop]. The dragged row is drawn
 * [draggedOffset] away from its place in the list, so it stays under the finger while the list
 * reorders and scrolls around it.
 */
class DrillDragState(
    initial: List<PlannedDrill>,
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val onDrop: (orderedIds: List<Long>) -> Unit,
) {
    var drills by mutableStateOf(initial)
        private set

    /** The drill being dragged or settling into place after the drop. */
    var draggedId by mutableStateOf<Long?>(null)
        private set

    var isDragging by mutableStateOf(false)
        private set

    private var startOffset = 0
    private var dragDelta by mutableFloatStateOf(0f)
    private val settle = Animatable(0f)

    // The list index the row had at the last swap. Until the list has laid out the swap, its positions
    // are stale and must not trigger another one.
    private var swappedAtIndex = -1

    private val draggedItem: LazyListItemInfo?
        get() = draggedId?.let { itemInfo(it) }

    val draggedOffset: Float
        get() = if (isDragging) draggedItem?.let { startOffset + dragDelta - it.offset } ?: 0f else settle.value

    /** Takes the latest drills from the database, except during a drag, when the local order leads. */
    fun sync(latest: List<PlannedDrill>) {
        if (!isDragging) drills = latest
    }

    fun onDragStart(drillId: Long) {
        val item = itemInfo(drillId) ?: return
        scope.launch { settle.snapTo(0f) } // also stops the previous row settling
        draggedId = drillId
        startOffset = item.offset
        dragDelta = 0f
        swappedAtIndex = -1
        isDragging = true
    }

    fun onDrag(deltaY: Float) {
        if (!isDragging) return
        dragDelta += deltaY
        swapWithNeighbourIfPassed()
    }

    /**
     * One frame of scrolling while the row is held near the top or bottom of the list. It stops at the
     * first and last drill, because scrolling further could push the dragged row out of the list.
     */
    suspend fun autoScrollStep() {
        val item = draggedItem ?: return
        val index = drills.indexOfFirst { it.id == draggedId }
        val top = item.offset + draggedOffset
        val info = listState.layoutInfo
        val step = when {
            top < info.viewportStartOffset + AUTO_SCROLL_EDGE_PX && index > 0 -> -AUTO_SCROLL_STEP_PX
            top + item.size > info.viewportEndOffset - AUTO_SCROLL_EDGE_PX && index < drills.lastIndex -> AUTO_SCROLL_STEP_PX
            else -> return
        }
        listState.scrollBy(step)
        swapWithNeighbourIfPassed()
    }

    fun onDragEnd() {
        if (!isDragging) return
        onDrop(drills.map { it.id })
        scope.launch {
            settle.snapTo(draggedOffset)
            isDragging = false
            settle.animateTo(0f)
            draggedId = null
        }
    }

    /**
     * Going down, the row swaps once its bottom edge passes the middle of the next drill; going up, once
     * its top edge passes the middle of the previous one. After a swap the row is clear of the point
     * that would swap it back, so rows of different heights don't flicker.
     */
    private fun swapWithNeighbourIfPassed() {
        val item = draggedItem ?: return
        if (item.index == swappedAtIndex) return
        val from = drills.indexOfFirst { it.id == draggedId }
        val top = item.offset + draggedOffset
        val to = when {
            drills.getOrNull(from + 1)?.let { itemInfo(it.id) }?.let { top + item.size > it.middle } == true -> from + 1
            drills.getOrNull(from - 1)?.let { itemInfo(it.id) }?.let { top < it.middle } == true -> from - 1
            else -> return
        }
        // A LazyColumn keeps its first visible item in place by key, which would scroll the list when
        // that item takes part in the swap. Scrolling to the current position turns this off.
        val first = listState.firstVisibleItemIndex
        if (item.index == first || item.index + (to - from) == first) {
            val offset = listState.firstVisibleItemScrollOffset
            scope.launch { listState.scrollToItem(first, offset) }
        }
        swappedAtIndex = item.index
        drills = drills.moved(from, to)
    }

    private fun itemInfo(drillId: Long): LazyListItemInfo? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == drillKey(drillId) }

    private val LazyListItemInfo.middle: Float get() = offset + size / 2f
}

/** A copy of the list with the element at [from] moved to index [to]. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }
