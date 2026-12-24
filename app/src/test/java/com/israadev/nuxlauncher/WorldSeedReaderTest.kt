package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.contenttools.WorldSeedReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/** Kiểm tra bộ đọc NBT tối thiểu cho level.dat (thuần JVM, không Android). */
class WorldSeedReaderTest {

    private fun string(name: String, value: String): ByteArray = out {
        tag(8)
        str(name)
        val bytes = value.toByteArray(Charsets.UTF_8)
        u16(bytes.size)
        raw(bytes)
    }

    private fun intTag(name: String, value: Int): ByteArray = out {
        tag(3)
        str(name)
        i32(value)
    }

    private fun longTag(name: String, value: Long): ByteArray = out {
        tag(4)
        str(name)
        i64(value)
    }

    private fun compound(name: String, vararg children: ByteArray): ByteArray = out {
        tag(10)
        str(name)
        children.forEach { raw(it) }
        tag(0)
    }

    private fun doc(vararg children: ByteArray): ByteArray = compound("", *children)

    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    @Test
    fun `reads seed name spawn and version from gzipped level dat`() {
        val nbt = doc(
            compound(
                "Data",
                string("LevelName", "Ellen World"),
                longTag("RandomSeed", -424242424242L),
                intTag("SpawnX", 120),
                intTag("SpawnY", 64),
                intTag("SpawnZ", -80),
                intTag("DataVersion", 3953),
                intTag("clearWeatherTime", 0)
            )
        )
        val info = WorldSeedReader.read(gzip(nbt), gzipped = true)
        assertEquals("Ellen World", info?.levelName)
        assertEquals(-424242424242L, info?.seed)
        assertEquals(120, info?.spawnX)
        assertEquals(64, info?.spawnY)
        assertEquals(-80, info?.spawnZ)
        assertEquals(3953, info?.dataVersion)
        assertEquals("https://www.chunkbase.com/apps/seed-map#seed=-424242424242", WorldSeedReader.chunkBaseUrl(info!!))
    }

    @Test
    fun `reads uncompressed nbt too`() {
        val nbt = doc(compound("Data", longTag("RandomSeed", 777L)))
        val info = WorldSeedReader.read(nbt, gzipped = false)
        assertEquals(777L, info?.seed)
        assertNull(info?.levelName)
    }

    @Test
    fun `ignores unknown tags and nested lists without breaking`() {
        val nbt = doc(
            intTag("outside", 1),
            compound(
                "Data",
                longTag("RandomSeed", 9L),
                out {
                    tag(9) // TAG_List
                    str("Scoreboard")
                    tag(10)
                    i32(1)
                    tag(8)
                    str("entry")
                    u16(2)
                    raw("hi".toByteArray())
                    tag(0)
                }
            )
        )
        assertEquals(9L, WorldSeedReader.read(nbt, false)?.seed)
    }

    @Test
    fun `rejects truncated corrupted and oversized data`() {
        assertNull(WorldSeedReader.read(byteArrayOf(), false))
        assertNull(WorldSeedReader.read(byteArrayOf(10, 0, 0, 9), false))
        assertNull(WorldSeedReader.read(byteArrayOf(0x1F.toByte(), 0x8B.toByte(), 0x00), true))
        val big = ByteArray(WorldSeedReader.MAX_COMPRESSED_BYTES.toInt() + 1)
        assertNull(WorldSeedReader.read(big, false))
    }

    @Test
    fun `chunkBaseUrl requires a seed`() {
        assertNull(WorldSeedReader.chunkBaseUrl(com.israadev.nuxlauncher.core.contenttools.WorldLevelInfo()))
    }

    private fun out(block: Out.() -> Unit): ByteArray = Out().apply(block).bytes

    private class Out {
        private val buffer = ByteArrayOutputStream()
        val bytes: ByteArray get() = buffer.toByteArray()
        fun tag(type: Int) { buffer.write(type) }
        fun raw(bytes: ByteArray) { buffer.write(bytes) }
        fun u16(value: Int) {
            buffer.write((value ushr 8) and 0xFF)
            buffer.write(value and 0xFF)
        }
        fun i32(value: Int) {
            buffer.write((value ushr 24) and 0xFF)
            buffer.write((value ushr 16) and 0xFF)
            buffer.write((value ushr 8) and 0xFF)
            buffer.write(value and 0xFF)
        }
        fun i64(value: Long) {
            i32((value ushr 32).toInt())
            i32(value.toInt())
        }
        fun str(value: String) {
            val b = value.toByteArray(Charsets.UTF_8)
            u16(b.size)
            raw(b)
        }
    }
}
