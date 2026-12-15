package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.NativeCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NativeCoreFallbackTest {

    @Test
    fun sha1KnownVectorsViaFallbackPath() {
        // Trên JVM unit test không có libejcore.so nên đường dự phòng Kotlin phải đúng tuyệt đối.
        assertEquals(
            "da39a3ee5e6b4b0d3255bfef95601890afd80709",
            NativeCore.sha1HexWithFallback(ByteArray(0))
        )
        assertEquals(
            "a9993e364706816aba3e25717850c26c9cd0d89d",
            NativeCore.sha1HexWithFallback("abc".toByteArray())
        )
    }

    @Test
    fun verifyIsCaseInsensitiveAndEmptyExpectedPasses() {
        assertTrue(NativeCore.verifyWithFallback("abc".toByteArray(), "A9993E364706816ABA3E25717850C26C9CD0D89D"))
        assertFalse(NativeCore.verifyWithFallback("abc".toByteArray(), "00003e364706816aba3e25717850c26c9cd0d89d"))
        assertTrue(NativeCore.verifyWithFallback("abc".toByteArray(), ""))
    }

    @Test
    fun verifyFileOnDisk() {
        val f = File.createTempFile("ejcore-test", ".bin")
        try {
            f.writeBytes("abc".toByteArray())
            assertTrue(NativeCore.verifyFile(f, "a9993e364706816aba3e25717850c26c9cd0d89d"))
            f.writeBytes("abd".toByteArray())
            assertFalse(NativeCore.verifyFile(f, "a9993e364706816aba3e25717850c26c9cd0d89d"))
        } finally {
            f.delete()
        }
    }
}
