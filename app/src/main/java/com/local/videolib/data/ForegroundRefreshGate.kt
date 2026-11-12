package com.local.videolib.data

/** Main-thread gate: background notifications only mark data dirty, without scheduling a read. */
internal class ForegroundRefreshGate {
    var isActive = false
        private set
    private var pending = false

    fun request(): Boolean { pending = true; return isActive }

    fun setActive(value: Boolean): Boolean {
        isActive = value
        return isActive && pending
    }

    fun takePending(): Boolean {
        if (!isActive || !pending) return false
        pending = false
        return true
    }
}
