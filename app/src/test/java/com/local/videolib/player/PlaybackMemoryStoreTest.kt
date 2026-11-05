package com.local.videolib.player

import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Test

class PlaybackMemoryStoreTest {
    @Test fun `reopening videos restores independent preferences and preserves other fields`() {
        val disk = MemoryPreferences()
        PlaybackMemoryStore(disk).apply {
            saveSpeed("video-a", 1.25f)
            saveResizeMode("video-a", 4)
            saveSpeed("video-b", 0.75f)
        }
        val reopened = PlaybackMemoryStore(disk)
        assertEquals(PlaybackPreference(1.25f, 4), reopened.preference("video-a"))
        assertEquals(PlaybackPreference(0.75f, 0), reopened.preference("video-b"))
        assertEquals(PlaybackPreference(), reopened.preference("new-video"))
        reopened.saveResizeMode("video-a", 3)
        assertEquals(PlaybackPreference(1.25f, 3), reopened.preference("video-a"))
    }

    @Test fun `bookmark add rename delete persist and stay scoped to their video`() {
        val disk = MemoryPreferences()
        val memory = PlaybackMemoryStore(disk)
        val a = memory.add("video-a", 42_000).single()
        val b = memory.add("video-b", 42_000).single()
        memory.rename("video-a", a.id, "重点情节")
        assertEquals("重点情节", PlaybackMemoryStore(disk).bookmarks("video-a").single().title)
        assertEquals(listOf(b), PlaybackMemoryStore(disk).bookmarks("video-b"))
        assertEquals(1, memory.add("video-a", 42_999).size)
        memory.delete("video-a", a.id)
        assertTrue(PlaybackMemoryStore(disk).bookmarks("video-a").isEmpty())
        assertEquals(listOf(b), PlaybackMemoryStore(disk).bookmarks("video-b"))
    }

    @Test fun `subtitle attachment delay and visibility persist per video`() {
        val disk = MemoryPreferences()
        val subtitle = AttachedSubtitle("123e4567-e89b-12d3-a456-426614174000.srt", "application/x-subrip", "中文字幕")
        PlaybackMemoryStore(disk).apply {
            saveAttachedSubtitle("a", subtitle)
            saveSubtitleDelay("a", 250)
            saveSubtitlesDisabled("a", true)
            saveSubtitleDelay("b", -300)
        }
        val reopened = PlaybackMemoryStore(disk)
        assertEquals(subtitle, reopened.attachedSubtitle("a"))
        assertNull(reopened.attachedSubtitle("b"))
        assertEquals(250, reopened.subtitleDelay("a"))
        assertEquals(-300, reopened.subtitleDelay("b"))
        assertTrue(reopened.subtitlesDisabled("a"))
        assertFalse(reopened.subtitlesDisabled("b"))
    }

    private class MemoryPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any>()
        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int) = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long) = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float) = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean) = data[key] as? Boolean ?: defValue
        override fun contains(key: String?) = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) { }
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) { }
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var clear = false
            private fun put(key: String?, value: Any?): SharedPreferences.Editor = apply { if (key != null) pending[key] = value }
            override fun putString(key: String?, value: String?) = put(key, value)
            override fun putStringSet(key: String?, values: MutableSet<String>?) = put(key, values?.toSet())
            override fun putInt(key: String?, value: Int) = put(key, value)
            override fun putLong(key: String?, value: Long) = put(key, value)
            override fun putFloat(key: String?, value: Float) = put(key, value)
            override fun putBoolean(key: String?, value: Boolean) = put(key, value)
            override fun remove(key: String?) = put(key, null)
            override fun clear(): SharedPreferences.Editor = apply { clear = true }
            override fun apply() { commit() }
            override fun commit(): Boolean {
                if (clear) data.clear()
                pending.forEach { (key, value) -> if (value == null) data.remove(key) else data[key] = value }
                return true
            }
        }
    }
}
