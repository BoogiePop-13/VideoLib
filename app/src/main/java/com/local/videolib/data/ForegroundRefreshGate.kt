package com.local.videolib.data

/** Main-thread gate: background notifications only mark data dirty, without scheduling a read. */
internal class ForegroundRefreshGate {
    var isActive = false
        private set
    private var pending = false

    var debounceMillis = 0L
        private set

    fun request(fromObserver: Boolean = false): Boolean {
        // A burst may delay another media notification, never an explicit refresh.
        if (!pending || !fromObserver) debounceMillis = if (fromObserver) 300L else 0L
        pending = true
        return isActive
    }

    fun setActive(value: Boolean): Boolean {
        isActive = value
        if (value && pending) debounceMillis = 0L
        return isActive && pending
    }

    fun takePending(): Boolean {
        if (!isActive || !pending) return false
        pending = false
        return true
    }
}
