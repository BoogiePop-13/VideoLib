package com.local.videolib.data

import org.junit.Assert.*
import org.junit.Test

class ForegroundRefreshGateTest {
    @Test fun manualRequestsSkipDelayAndCannotBePostponedByANotification() {
        val gate = ForegroundRefreshGate()
        gate.setActive(true)
        gate.request()
        assertEquals(0L, gate.debounceMillis)
        gate.request(fromObserver = true)
        assertEquals(0L, gate.debounceMillis)
        assertTrue(gate.takePending())
        gate.request(fromObserver = true)
        assertEquals(300L, gate.debounceMillis)
        gate.request()
        assertEquals(0L, gate.debounceMillis)
    }

    @Test fun returningAfterBackgroundChangesRefreshesImmediately() {
        val gate = ForegroundRefreshGate()
        repeat(100) { gate.request(fromObserver = true) }
        assertTrue(gate.setActive(true))
        assertEquals(0L, gate.debounceMillis)
        assertTrue(gate.takePending())
    }

    @Test fun `background changes collapse into one refresh on return`() {
        val gate = ForegroundRefreshGate()
        var dispatched = 0
        repeat(1000) { if (gate.request()) dispatched++ }
        assertEquals(0, dispatched)
        assertFalse(gate.takePending())
        assertTrue(gate.setActive(true))
        assertTrue(gate.takePending())
        assertFalse(gate.takePending())
        println("MEDIA_REFRESH_GATE background_events=1000 dispatched=$dispatched foreground_refreshes=1")
    }

    @Test fun `stopping before a queued refresh retains its work for the next foreground entry`() {
        val gate = ForegroundRefreshGate()
        gate.setActive(true)
        assertTrue(gate.request())
        gate.setActive(false)
        assertFalse(gate.takePending())
        assertTrue(gate.setActive(true))
        assertTrue(gate.takePending())
    }

    @Test fun `changes received while reading remain eligible for a second refresh`() {
        val gate = ForegroundRefreshGate()
        gate.setActive(true)
        gate.request()
        assertTrue(gate.takePending())
        gate.request()
        assertTrue(gate.takePending())
        assertFalse(gate.takePending())
    }

    @Test fun `returning without pending changes does not start additional reads`() {
        val gate = ForegroundRefreshGate()
        assertFalse(gate.setActive(true))
        gate.setActive(false)
        assertFalse(gate.setActive(true))
        assertTrue(gate.isActive)
    }
}
