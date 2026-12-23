package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.assistant.AssistantSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pembersih teks sebelum dikirim ke penyedia AI: tidak ada token/email/path yang lolos. */
class AssistantSanitizerTest {

    @Test
    fun `blank text stays empty`() {
        assertEquals("", AssistantSanitizer.sanitize("   \n "))
    }

    @Test
    fun `session tokens are redacted by the existing log redactor`() {
        val out = AssistantSanitizer.sanitize("args: --accessToken abc123 --session xyz789")
        assertFalse(out.contains("abc123"))
        assertFalse(out.contains("xyz789"))
        assertTrue(out.contains("***"))
    }

    @Test
    fun `emails are removed`() {
        val out = AssistantSanitizer.sanitize("Pemain player@example.com crash di dunia")
        assertFalse(out.contains("player@example.com"))
        assertTrue(out.contains("[email]"))
    }

    @Test
    fun `android and linux paths are removed`() {
        val out = AssistantSanitizer.sanitize(
            "java.io.FileNotFoundException: /data/user/0/com.ellenjoe.launcher/files/mods/sodium.jar (No such file)"
        )
        assertFalse(out.contains("/data/user/0"))
        assertFalse(out.contains("sodium.jar"))
        assertTrue(out.contains("[path]"))
    }

    @Test
    fun `home and windows paths are removed`() {
        val out = AssistantSanitizer.sanitize(
            "at /home/ellen/Documents/log.txt and C:\\Users\\Ellen\\AppData\\game.log"
        )
        assertFalse(out.contains("Ellen"))
        assertTrue(out.contains("[path]"))
    }

    @Test
    fun `api key shapes are removed even without a token keyword`() {
        val out = AssistantSanitizer.sanitize(
            "key1 AIzaSyA1234567890abcdefghijklmnopqrstuv key2 sk-abcdefghijklmnopqrstuv"
        )
        assertFalse(out.contains("AIzaSyA1234567890abcdefghijklmnopqrstuv"))
        assertFalse(out.contains("sk-abcdefghijklmnopqrstuv"))
        assertTrue(out.contains("***"))
    }

    @Test
    fun `the active secret is removed exactly`() {
        val secret = "my-own-secret-key-123"
        val out = AssistantSanitizer.sanitize("kunci saya $secret tolong jangan bocor", secret)
        assertFalse(out.contains(secret))
        assertTrue(out.contains("***"))
    }

    @Test
    fun `url credentials are removed but the host stays`() {
        val out = AssistantSanitizer.sanitize("lihat https://user:pass@example.com/path")
        assertFalse(out.contains("user:pass"))
        assertTrue(out.contains("example.com"))
    }

    @Test
    fun `long logs are trimmed to the limit keeping head and tail`() {
        val text = "AWAL-" + "x".repeat(20_000) + "-AKHIR"
        val out = AssistantSanitizer.sanitize(text)
        assertTrue(out.length <= AssistantSanitizer.MAX_CHARS)
        assertTrue(out.startsWith("AWAL-"))
        assertTrue(out.endsWith("-AKHIR"))
        assertTrue(out.contains("[...]"))
    }

    @Test
    fun `normal crash lines survive`() {
        val line = "java.lang.OutOfMemoryError: Java heap space at net.minecraft.Minecraft.run(Minecraft.java:1)"
        assertEquals(line, AssistantSanitizer.sanitize(line))
    }
}
