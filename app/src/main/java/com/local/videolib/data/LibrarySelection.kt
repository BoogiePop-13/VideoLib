package com.local.videolib.data

internal object LibrarySelection {
    fun areAllSelected(selected: Set<Long>, candidates: Set<Long>): Boolean =
        candidates.isNotEmpty() && selected.containsAll(candidates)

    fun toggleAll(selected: Set<Long>, candidates: Set<Long>): Set<Long> =
        if (areAllSelected(selected, candidates)) emptySet() else candidates
}
