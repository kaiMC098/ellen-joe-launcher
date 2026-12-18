package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.streamer.redactSession
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokRedactionTest {

    @Test
    fun `redactSession hides session id value from log text`() {
        val secret = "abc123SECRET_session"
        val text = "connecting tiktok sessionId=$secret user=ellen"
        val redacted = redactSession(text)

        assertFalse("sessionId value must not leak", redacted.contains(secret))
        assertTrue("redaction marker should be present", redacted.contains("[REDACTED]"))
        assertTrue("non-sensitive text should remain", redacted.contains("user=ellen"))
    }

    @Test
    fun `redactSession hides cookie style session token`() {
        val secret = "tt-session-cookie-value-xyz"
        val text = "headers: cookie=sessionid=$secret; other=1"
        val redacted = redactSession(text)

        assertFalse("cookie session value must not leak", redacted.contains(secret))
        assertTrue(redacted.contains("[REDACTED]"))
    }

    @Test
    fun `redactSession leaves normal text unchanged`() {
        val text = "TikTok live connected for user ellenjoe"
        assertTrue(redactSession(text) == text)
    }
}
