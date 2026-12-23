package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.contenttools.ContentFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class ContentFilesTest {

    @Test
    fun `child rejects escapes and separators`() {
        val dir = Files.createTempDirectory("content-files").toFile()
        assertNotNull(ContentFiles.child(dir, "ok.txt"))
        assertNull(ContentFiles.child(dir, "../ok.txt"))
        assertNull(ContentFiles.child(dir, "a/b.txt"))
        assertNull(ContentFiles.child(dir, "a\\b.txt"))
        assertNull(ContentFiles.child(dir, ".."))
        assertNull(ContentFiles.child(dir, ""))
        assertNull(ContentFiles.child(dir, "/abs.txt"))
    }

    @Test
    fun `copy capped stops at the limit and cleans the partial file`() {
        val dir = Files.createTempDirectory("content-copy").toFile()
        val target = File(dir, "out.bin")
        val tooBig = ContentFiles.copyCapped(ByteArrayInputStream(ByteArray(11)), target, 10)
        assertNull(tooBig)
        assertFalse(target.exists())
        assertTrue(dir.listFiles().isNullOrEmpty())

        val ok = ContentFiles.copyCapped(ByteArrayInputStream(ByteArray(10)), target, 10)
        assertEquals(10L, ok)
        assertEquals(10L, target.length())
    }

    @Test
    fun `move without replace never overwrites`() {
        val dir = Files.createTempDirectory("content-move").toFile()
        val source = File(dir, "source.bin").apply { writeText("baru") }
        val target = File(dir, "target.bin").apply { writeText("lama") }
        assertFalse(ContentFiles.moveNoReplace(source, target))
        assertTrue(source.exists())
        assertEquals("lama", target.readText())
        val free = File(dir, "free.bin")
        assertTrue(ContentFiles.moveNoReplace(source, free))
        assertFalse(source.exists())
        assertEquals("baru", free.readText())
    }

    @Test
    fun `dir size and file count walk subdirectories`() {
        val dir = Files.createTempDirectory("content-size").toFile()
        File(dir, "a/b").mkdirs()
        File(dir, "a/one.bin").writeBytes(ByteArray(3))
        File(dir, "a/b/two.bin").writeBytes(ByteArray(4))
        assertEquals(7L, ContentFiles.dirSize(dir))
        assertEquals(2, ContentFiles.fileCount(dir))
    }

    @Test
    fun `format size uses readable units`() {
        assertEquals("512 B", ContentFiles.formatSize(512))
        assertEquals("1.0 KB", ContentFiles.formatSize(1024))
        assertEquals("1.5 KB", ContentFiles.formatSize(1536))
        assertEquals("1.0 MB", ContentFiles.formatSize(1024L * 1024L))
        assertEquals("1.0 GB", ContentFiles.formatSize(1024L * 1024L * 1024L))
    }
}
