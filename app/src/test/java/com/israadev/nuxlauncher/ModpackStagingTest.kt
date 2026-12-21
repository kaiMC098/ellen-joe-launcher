package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.modpack.ModpackStaging
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Penampung modpack yang belum selesai dipasang: salinan utuh, salinan terputus, dan kegagalan salin. */
class ModpackStagingTest {

    private fun newInstanceDir(): File =
        File(System.getProperty("java.io.tmpdir"), "staging-${System.nanoTime()}").apply { mkdirs() }

    private fun zipFile(dir: File, name: String): File {
        val file = File(dir, name)
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("modrinth.index.json"))
            zip.write("""{"formatVersion":1,"game":"minecraft","name":"Pack","dependencies":{"minecraft":"1.20.1"}}""".toByteArray())
            zip.closeEntry()
        }
        return file
    }

    @Test
    fun `stage copies archive and pending finds it`() {
        val instanceDir = newInstanceDir()
        val source = zipFile(instanceDir, "asli.mrpack")
        try {
            val staged = ModpackStaging.stage(instanceDir, source, "kumpulan.mrpack")
            assertTrue(staged.exists())
            assertEquals("kumpulan.mrpack", staged.name)
            assertEquals(staged, ModpackStaging.pending(instanceDir))
            assertTrue(ModpackStaging.hasPending(instanceDir))
        } finally {
            instanceDir.deleteRecursively()
        }
    }

    @Test
    fun `pending recovers a complete part file`() {
        val instanceDir = newInstanceDir()
        try {
            val dir = File(instanceDir, ModpackStaging.DIR_NAME).apply { mkdirs() }
            val part = zipFile(dir, "kumpulan.mrpack.part")

            val pending = ModpackStaging.pending(instanceDir)

            assertEquals("kumpulan.mrpack", pending?.name)
            assertTrue(pending!!.exists())
            assertTrue(!part.exists())
        } finally {
            instanceDir.deleteRecursively()
        }
    }

    @Test
    fun `pending discards a broken part file`() {
        val instanceDir = newInstanceDir()
        try {
            val dir = File(instanceDir, ModpackStaging.DIR_NAME).apply { mkdirs() }
            val part = File(dir, "rusak.mrpack.part").apply { writeText("bukan zip") }

            assertNull(ModpackStaging.pending(instanceDir))
            assertTrue(!part.exists())
            assertTrue(!ModpackStaging.hasPending(instanceDir))
        } finally {
            instanceDir.deleteRecursively()
        }
    }

    @Test
    fun `failed stage keeps the previous archive`() {
        val instanceDir = newInstanceDir()
        try {
            val first = zipFile(instanceDir, "pertama.mrpack")
            val staged = ModpackStaging.stage(instanceDir, first, "kumpulan.mrpack")

            val missing = File(instanceDir, "tidak-ada.mrpack")
            runCatching { ModpackStaging.stage(instanceDir, missing, "baru.mrpack") }

            assertEquals(staged, ModpackStaging.pending(instanceDir))
        } finally {
            instanceDir.deleteRecursively()
        }
    }
}
