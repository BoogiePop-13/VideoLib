package com.local.videolib.data

internal object LibrarySelection {
    fun <T> areAllSelected(selected: Set<T>, candidates: Set<T>): Boolean =
        candidates.isNotEmpty() && selected.containsAll(candidates)

    fun <T> toggleAll(selected: Set<T>, candidates: Set<T>): Set<T> =
        if (areAllSelected(selected, candidates)) emptySet() else candidates
}
