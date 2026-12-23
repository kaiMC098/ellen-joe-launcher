package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.contenttools.SchematicLibrary
import com.israadev.nuxlauncher.core.contenttools.SchematicResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files

class SchematicLibraryTest {

    private fun tempDir(): File = Files.createTempDirectory("schem-test").toFile()

    private fun source(dir: File, name: String, bytes: ByteArray = byteArrayOf(1, 2, 3)): File =
        File(dir, name).apply { writeBytes(bytes) }

    @Test
    fun `safe import name strips folders and keeps supported extension`() {
        assertEquals("evil.schem", SchematicLibrary.safeImportName("../../evil.schem"))
        assertEquals("castle.litematic", SchematicLibrary.safeImportName("a/b/c/castle.litematic"))
        assertEquals("build.schematic", SchematicLibrary.safeImportName("build.schematic"))
    }

    @Test
    fun `safe import name rejects unsupported or blank`() {
        assertNull(SchematicLibrary.safeImportName("mod.jar"))
        assertNull(SchematicLibrary.safeImportName(""))
        assertNull(SchematicLibrary.safeImportName(null))
        assertNull(SchematicLibrary.safeImportName("no-extension"))
    }

    @Test
    fun `strict name rejects paths and unsupported extensions`() {
        assertEquals("ok.schem", SchematicLibrary.strictName("ok.schem"))
        assertNull(SchematicLibrary.strictName("../ok.schem"))
        assertNull(SchematicLibrary.strictName("a/b.schem"))
        assertNull(SchematicLibrary.strictName("ok.exe"))
        assertNull(SchematicLibrary.strictName(".."))
    }

    @Test
    fun `import copies file and list reports size`() {
        val dir = tempDir()
        val target = File(dir, "schematics")
        val src = source(dir, "house.schem", ByteArray(10) { 1 })
        val result = SchematicLibrary.import(target, src)
        assertTrue(result is SchematicResult.Imported)
        val list = SchematicLibrary.list(target)
        assertEquals(1, list.size)
        assertEquals("house.schem", list[0].name)
        assertEquals(10L, list[0].sizeBytes)
    }

    @Test
    fun `import never overwrites duplicate names`() {
        val dir = tempDir()
        val target = File(dir, "schematics")
        val src = source(dir, "house.schem")
        assertTrue(SchematicLibrary.import(target, src) is SchematicResult.Imported)
        val second = SchematicLibrary.import(target, src)
        assertTrue(second is SchematicResult.Imported)
        assertEquals("house_2.schem", (second as SchematicResult.Imported).entry.name)
        assertEquals(2, SchematicLibrary.list(target).size)
    }

    @Test
    fun `import rejects oversized file before copying`() {
        val dir = tempDir()
        val target = File(dir, "schematics")
        val big = File(dir, "big.schem")
        RandomAccessFile(big, "rw").use { it.setLength(SchematicLibrary.MAX_BYTES + 1) }
        val result = SchematicLibrary.import(target, big)
        assertEquals(SchematicResult.Failed(SchematicLibrary.MSG_TOO_BIG), result)
        assertTrue(!target.exists() || target.listFiles().isNullOrEmpty())
    }

    @Test
    fun `importStream enforces cap and leaves no partial file`() {
        val dir = tempDir()
        val target = File(dir, "schematics")
        val result = SchematicLibrary.importStream(
            target,
            ByteArrayInputStream(ByteArray(9)),
            "big.schem",
            maxBytes = 8
        )
        assertEquals(SchematicResult.Failed(SchematicLibrary.MSG_TOO_BIG), result)
        assertTrue(target.listFiles().isNullOrEmpty())
    }

    @Test
    fun `importStream accepts valid data`() {
        val dir = tempDir()
        val target = File(dir, "schematics")
        val result = SchematicLibrary.importStream(target, ByteArrayInputStream(ByteArray(4)), "ok.schem")
        assertTrue(result is SchematicResult.Imported)
        assertEquals(4L, SchematicLibrary.list(target).single().sizeBytes)
    }

    @Test
    fun `rename works and refuses escape`() {
        val dir = tempDir()
        val target = File(dir, "schematics")
        SchematicLibrary.import(target, source(dir, "a.schem"))
        assertTrue(SchematicLibrary.rename(target, "a.schem", "b.schem") is SchematicResult.Renamed)
        assertEquals("b.schem", SchematicLibrary.list(target).single().name)
        assertTrue(SchematicLibrary.rename(target, "b.schem", "../x.schem") is SchematicResult.Failed)
        assertEquals("b.schem", SchematicLibrary.list(target).single().name)
    }

    @Test
    fun `delete only removes supported direct child`() {
        val dir = tempDir()
        val target = File(dir, "schematics")
        val outside = source(dir, "outside.schem")
        SchematicLibrary.import(target, source(dir, "a.schem"))
        assertTrue(SchematicLibrary.delete(target, "../outside.schem") is SchematicResult.Failed)
        assertTrue(outside.exists())
        assertTrue(SchematicLibrary.delete(target, "a.schem") is SchematicResult.Deleted)
        assertTrue(SchematicLibrary.list(target).isEmpty())
    }

    @Test
    fun `share file rejects traversal and missing files`() {
        val dir = tempDir()
        val target = File(dir, "schematics")
        SchematicLibrary.import(target, source(dir, "a.schem"))
        assertEquals("a.schem", SchematicLibrary.shareFile(target, "a.schem")?.name)
        assertNull(SchematicLibrary.shareFile(target, "../a.schem"))
        assertNull(SchematicLibrary.shareFile(target, "missing.schem"))
    }

    @Test
    fun `list ignores folders and unsupported files`() {
        val dir = tempDir()
        File(dir, "notes.txt").writeText("x")
        File(dir, "folder.schem").mkdirs()
        source(dir, "real.schem")
        val list = SchematicLibrary.list(dir)
        assertEquals(listOf("real.schem"), list.map { it.name })
        assertFalse(File(dir, "folder.schem").isFile)
    }
}
