package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.mods.CurseForgeApi
import org.junit.Assert.assertEquals
import org.junit.Test

/** Kunci API yang ditempel dari halaman CurseForge sering membawa spasi/karakter tak terlihat. */
class CurseForgeKeyTest {

    @Test
    fun `sanitize removes whitespace quotes and invisible characters`() {
        assertEquals(
            "abc123.def",
            CurseForgeApi.sanitizeKey(" \"abc 123.def\"\n\u200B\uFEFF")
        )
    }

    @Test
    fun `sanitize keeps the key characters`() {
        assertEquals("\$2a\$10\$XyZ", CurseForgeApi.sanitizeKey("\$2a\$10\$XyZ"))
    }
}
