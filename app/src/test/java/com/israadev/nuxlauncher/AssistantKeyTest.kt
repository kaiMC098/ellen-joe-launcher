package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.assistant.AssistantKey
import com.israadev.nuxlauncher.core.assistant.AssistantKeyStore
import com.israadev.nuxlauncher.core.assistant.AssistantProviderType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Penyamaran kunci API asisten dan alur simpan/baca/hapus lewat antarmuka penyimpanan. */
class AssistantKeyTest {

    private class MemoryKeyStore(initial: String = "") : AssistantKeyStore {
        private var value = initial
        override fun read(): String = value
        override fun write(value: String): Boolean {
            this.value = AssistantKey.sanitize(value)
            return true
        }
        override fun remove() {
            value = ""
        }
    }

    @Test
    fun `sanitize removes whitespace quotes and invisible characters`() {
        assertEquals("AIza123.abc", AssistantKey.sanitize(" \"AIza 123.abc\"\n\u200B\uFEFF"))
    }

    @Test
    fun `empty key masks to empty`() {
        assertEquals("", AssistantKey.mask(""))
        assertEquals("", AssistantKey.mask("   "))
    }

    @Test
    fun `short keys are fully masked`() {
        val masked = AssistantKey.mask("shortkey")
        assertEquals(AssistantKey.MASK, masked)
        assertFalse(masked.contains("shortkey"))
        assertFalse(masked.contains("key"))
    }

    @Test
    fun `long keys keep only the last four characters`() {
        val key = "AIzaSyA1234567890abcdefghijklmnop"
        val masked = AssistantKey.mask(key)
        assertTrue(masked.startsWith(AssistantKey.MASK))
        assertTrue(masked.endsWith("mnop"))
        assertFalse(masked.contains(key))
        assertFalse(masked.contains("AIza"))
    }

    @Test
    fun `store round-trip saves sanitized key and removes it`() {
        val store = MemoryKeyStore()
        assertTrue(store.write(" \"sk-abc 123\"\n"))
        assertEquals("sk-abc123", store.read())
        store.remove()
        assertEquals("", store.read())
    }

    @Test
    fun `provider hints mention the expected key shape`() {
        assertTrue(AssistantKey.hintFor(AssistantProviderType.GEMINI).contains("AIza"))
        assertTrue(AssistantKey.hintFor(AssistantProviderType.OPENAI_COMPATIBLE).contains("sk-"))
    }
}
