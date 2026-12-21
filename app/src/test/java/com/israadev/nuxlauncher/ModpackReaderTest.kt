package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.modpack.ModpackReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Kiểm tra metadata modpack được đọc đúng trước khi tạo instance mới. */
class ModpackReaderTest {

    private fun pack(json: String): File {
        val file = File(System.getProperty("java.io.tmpdir"), "mrpack-${System.nanoTime()}.mrpack")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("modrinth.index.json"))
            zip.write(json.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return file
    }

    @Test
    fun `reads name minecraft loader loader version and file count`() {
        val file = pack(
            """
            {"formatVersion":1,"game":"minecraft","name":"Test Pack","versionId":"1.2.3",
             "dependencies":{"minecraft":"1.20.1","fabric-loader":"0.14.21"},
             "files":[{"path":"mods/a.jar","downloads":["https://example.com/a.jar"]},
                      {"path":"config/b.json","downloads":["https://example.com/b.json"]}]}
            """.trimIndent()
        )
        try {
            val info = ModpackReader.read(file)
            assertEquals("Test Pack", info.title)
            assertEquals("1.20.1", info.minecraft)
            assertEquals("fabric", info.loader)
            assertEquals("0.14.21", info.loaderVersion)
            assertEquals(2, info.fileCount)
            assertEquals(ModpackReader.Source.MODRINTH, info.source)
        } finally {
            file.delete()
        }
    }

    @Test
    fun `file count ignores server-only entries`() {
        val file = pack(
            """
            {"formatVersion":1,"game":"minecraft","name":"Test Pack",
             "dependencies":{"minecraft":"1.20.1","fabric-loader":"0.14.21"},
             "files":[
               {"path":"mods/a.jar","downloads":["https://example.com/a.jar"]},
               {"path":"mods/server-only.jar","downloads":["https://example.com/s.jar"],"env":{"client":"unsupported","server":"required"}},
               {"path":"mods/b.jar","downloads":["https://example.com/b.jar"],"env":{"client":"required"}}
             ]}
            """.trimIndent()
        )
        try {
            assertEquals(2, ModpackReader.read(file).fileCount)
        } finally {
            file.delete()
        }
    }

    @Test
    fun `reads multimc mmc-pack metadata and instance name`() {
        val file = File(System.getProperty("java.io.tmpdir"), "mmc-${System.nanoTime()}.zip")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("mmc-pack.json"))
            zip.write(
                """{"formatVersion":1,"components":[
                   {"uid":"net.minecraft","version":"1.20.1"},
                   {"uid":"net.fabricmc.fabric-loader","version":"0.15.7"}]}""".toByteArray()
            )
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("instance.cfg"))
            zip.write("name=My Pack\nMaxMemAlloc=4096\nOverrides=mmc-pack.json\n".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("minecraft/mods/a.jar"))
            zip.write(byteArrayOf(1))
            zip.closeEntry()
        }
        try {
            val info = ModpackReader.read(file)
            assertEquals("My Pack", info.title)
            assertEquals("1.20.1", info.minecraft)
            assertEquals("fabric", info.loader)
            assertEquals("0.15.7", info.loaderVersion)
            assertEquals(1, info.fileCount)
            assertEquals(4096, info.ramMb ?: 0)
            assertEquals(ModpackReader.Source.MULTIMC, info.source)
        } finally {
            file.delete()
        }
    }

    @Test
    fun `rejects archive without modpack metadata`() {
        val file = pack("{}")
        try {
            ModpackReader.read(file)
            assertTrue("Expected ReadException", false)
        } catch (e: ModpackReader.ReadException) {
            assertTrue(e.message!!.isNotBlank())
        } finally {
            file.delete()
        }
    }
}
