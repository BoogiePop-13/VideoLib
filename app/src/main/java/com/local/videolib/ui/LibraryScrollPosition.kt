package com.local.videolib.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll

@Composable
internal fun rememberLibraryScrollPosition(): LibraryScrollPosition {
    val threeColumns = rememberLazyGridState()
    val twoColumns = rememberLazyGridState()
    val list = rememberLazyListState()
    return remember(threeColumns, twoColumns, list) {
        LibraryScrollPosition(threeColumns, twoColumns, list)
    }
}

internal class LibraryScrollPosition(
    private val threeColumns: LazyGridState,
    private val twoColumns: LazyGridState,
    val list: LazyListState,
) {
    // Outgoing and incoming grids coexist during the shared cover transition.
    fun gridFor(mode: Int): LazyGridState = if (mode == 1) twoColumns else threeColumns

    private data class Anchor(val id: Any, val index: Int)

    // A grid can only place the whole row. Remember the actual item across further view changes.
    private var restoredAnchor: Anchor? = null

    val trackMovement = Modifier.nestedScroll(object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed.y != 0f) clearRestoredAnchor()
            return Offset.Zero
        }
    })

    fun clearRestoredAnchor() {
        restoredAnchor = null
    }

    fun reset() {
        clearRestoredAnchor()
        threeColumns.requestScrollToItem(0)
        twoColumns.requestScrollToItem(0)
        list.requestScrollToItem(0)
    }

    fun <T> changeView(
        fromMode: Int,
        toMode: Int,
        headerHeight: Int,
        items: List<T>,
        itemIndices: Map<Any, Int>? = null,
        idOf: (T) -> Any,
    ) {
        if (fromMode == toMode) return
        fun resolve(anchor: Anchor): Anchor? {
            if (itemIndices != null) return itemIndices[anchor.id]?.let { Anchor(anchor.id, it) }
            if (items.getOrNull(anchor.index - 1)?.let(idOf) == anchor.id) return anchor
            val index = items.indexOfFirst { idOf(it) == anchor.id }
            return if (index >= 0) Anchor(anchor.id, index + 1) else null
        }
        val anchor = restoredAnchor?.let(::resolve) ?: visibleAnchor(fromMode, headerHeight, itemIndices)?.let(::resolve)
        restoredAnchor = anchor
        val index = anchor?.index ?: 0
        val offset = if (anchor != null) -headerHeight else 0
        if (toMode == 2) list.requestScrollToItem(index, offset) else gridFor(toMode).requestScrollToItem(index, offset)
    }

    private fun visibleAnchor(mode: Int, headerHeight: Int, itemIndices: Map<Any, Int>?): Anchor? {
        // Index zero is the title spacer. Leave the true start of the page at index zero.
        if (mode == 2) {
            if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) return null
            val item = list.layoutInfo.visibleItemsInfo.firstOrNull {
                it.index > 0 && it.offset + it.size > headerHeight && (itemIndices == null || it.key in itemIndices)
            }
            return item?.let { Anchor(it.key, it.index) }
        }
        val grid = gridFor(mode)
        if (grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0) return null
        val item = grid.layoutInfo.visibleItemsInfo.firstOrNull {
            it.index > 0 && it.offset.y + it.size.height > headerHeight && (itemIndices == null || it.key in itemIndices)
        }
        return item?.let { Anchor(it.key, it.index) }
    }
}
