package com.local.videolib.player

import org.junit.Assert.*
import org.junit.Test

class ExternalVideoPolicyTest {
    @Test fun `external input accepts only view content video`() {
        assertTrue(ExternalVideoPolicy.accepts("android.intent.action.VIEW", "content", "provider", "video/mp4"))
        assertFalse(ExternalVideoPolicy.accepts("internal.OPEN", "content", "media", "video/mp4"))
        assertFalse(ExternalVideoPolicy.accepts("android.intent.action.VIEW", "https", "server", "video/mp4"))
        assertFalse(ExternalVideoPolicy.accepts("android.intent.action.VIEW", "file", "", "video/mp4"))
        assertFalse(ExternalVideoPolicy.accepts("android.intent.action.VIEW", "content", "", "video/mp4"))
        assertFalse(ExternalVideoPolicy.accepts("android.intent.action.VIEW", "content", "provider", "text/plain"))
    }

    @Test fun `external identities cannot overwrite library resume keys`() {
        val key = ExternalVideoPolicy.mediaKey("content://provider/document/123")
        assertNull(key.toLongOrNull())
        assertNotEquals("123", key)
        assertEquals(key, ExternalVideoPolicy.mediaKey("content://provider/document/123"))
    }
}
