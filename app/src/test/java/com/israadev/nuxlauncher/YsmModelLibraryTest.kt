package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.contenttools.YsmDuplicatePolicy
import com.israadev.nuxlauncher.core.contenttools.YsmImportResult
import com.israadev.nuxlauncher.core.contenttools.YsmModelLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class YsmModelLibraryTest {

    private fun tempDir(): File = Files.createTempDirectory("ysm-test").toFile()

    private fun zip(file: File, entries: Map<String, ByteArray>): File {
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, data) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun modelEntries(name: String): Map<String, ByteArray> = mapOf(
        "$name/ysm.json" to """{"name":"$name"}""".toByteArray(),
        "$name/models/main.json" to byteArrayOf(1, 2),
        "$name/textures/skin.png" to byteArrayOf(3, 4, 5)
    )

    @Test
    fun `archive installs model folder with subdirectories`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        val archive = zip(File(dir, "pack.zip"), modelEntries("MyModel"))
        val result = YsmModelLibrary.importArchive(custom, archive)
        assertTrue(result is YsmImportResult.Done)
        assertEquals(listOf("MyModel"), (result as YsmImportResult.Done).imported)
        assertTrue(File(custom, "MyModel/ysm.json").isFile)
        assertTrue(File(custom, "MyModel/models/main.json").isFile)
        assertTrue(File(custom, "MyModel/textures/skin.png").isFile)
        // Folder sementara tidak tertinggal.
        assertEquals(listOf("MyModel"), custom.list()!!.toList())
    }

    @Test
    fun `duplicate name is renamed by default`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        YsmModelLibrary.importArchive(custom, zip(File(dir, "a.zip"), modelEntries("Model")))
        val second = YsmModelLibrary.importArchive(custom, zip(File(dir, "b.zip"), modelEntries("Model")))
        assertEquals(listOf("Model_2"), (second as YsmImportResult.Done).imported)
        assertTrue(File(custom, "Model/ysm.json").isFile)
        assertTrue(File(custom, "Model_2/ysm.json").isFile)
    }

    @Test
    fun `duplicate name can reuse the existing model without overwriting it`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        File(custom, "Model").mkdirs()
        File(custom, "Model/ysm.json").writeText("lama")
        val result = YsmModelLibrary.importArchive(
            custom,
            zip(File(dir, "a.zip"), modelEntries("Model")),
            policy = YsmDuplicatePolicy.REUSE
        )
        val done = result as YsmImportResult.Done
        assertTrue(done.imported.isEmpty())
        assertEquals(listOf("Model"), done.reused)
        assertEquals("lama", File(custom, "Model/ysm.json").readText())
        assertEquals(listOf("Model"), custom.list()!!.toList())
    }

    @Test
    fun `zip slip entry is rejected and nothing is written outside`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        val archive = zip(
            File(dir, "evil.zip"),
            mapOf(
                "Good/ysm.json" to "{}".toByteArray(),
                "../evil.txt" to "owned".toByteArray()
            )
        )
        val result = YsmModelLibrary.importArchive(custom, archive)
        assertEquals(YsmImportResult.Failed(YsmModelLibrary.MSG_UNSAFE), result)
        assertFalse(File(dir, "evil.txt").exists())
        assertTrue(!custom.exists() || custom.listFiles().isNullOrEmpty())
    }

    @Test
    fun `absolute entry is rejected`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        val archive = zip(
            File(dir, "evil.zip"),
            mapOf("/absolute.txt" to "x".toByteArray())
        )
        val result = YsmModelLibrary.importArchive(custom, archive)
        assertEquals(YsmImportResult.Failed(YsmModelLibrary.MSG_UNSAFE), result)
    }

    @Test
    fun `one archive can contain several models`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        val entries = modelEntries("A") + modelEntries("B")
        val result = YsmModelLibrary.importArchive(custom, zip(File(dir, "multi.zip"), entries))
        assertEquals(listOf("A", "B"), (result as YsmImportResult.Done).imported)
    }

    @Test
    fun `manifest at archive root uses fallback name`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        val archive = zip(
            File(dir, "CoolPack.zip"),
            mapOf(
                "ysm.json" to "{}".toByteArray(),
                "models/main.json" to byteArrayOf(1)
            )
        )
        val result = YsmModelLibrary.importArchive(custom, archive, fallbackName = "CoolPack")
        assertEquals(listOf("CoolPack"), (result as YsmImportResult.Done).imported)
        assertTrue(File(custom, "CoolPack/ysm.json").isFile)
        assertTrue(File(custom, "CoolPack/models/main.json").isFile)
    }

    @Test
    fun `model roots ignore a model nested inside another model`() {
        val dir = tempDir()
        val outer = File(dir, "Outer").apply { mkdirs() }
        File(outer, "ysm.json").writeText("{}")
        val inner = File(outer, "sub").apply { mkdirs() }
        File(inner, "ysm.json").writeText("{}")
        assertEquals(listOf(outer), YsmModelLibrary.modelRoots(dir))
    }

    @Test
    fun `archive without manifest is rejected`() {
        val dir = tempDir()
        val archive = zip(File(dir, "notmodel.zip"), mapOf("readme.txt" to "hi".toByteArray()))
        assertEquals(
            YsmImportResult.Failed(YsmModelLibrary.MSG_NOT_A_MODEL),
            YsmModelLibrary.importArchive(File(dir, "custom"), archive)
        )
    }

    @Test
    fun `folder import keeps subdirectories`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        val source = File(dir, "MyModel")
        File(source, "models").mkdirs()
        File(source, "ysm.json").writeText("{}")
        File(source, "models/main.json").writeText("{}")
        val result = YsmModelLibrary.importFolder(custom, source)
        assertEquals(listOf("MyModel"), (result as YsmImportResult.Done).imported)
        assertTrue(File(custom, "MyModel/models/main.json").isFile)
    }

    @Test
    fun `list and delete stay inside custom folder`() {
        val dir = tempDir()
        val custom = File(dir, "custom")
        File(custom, "M1").mkdirs()
        File(custom, "M1/ysm.json").writeText("{}")
        File(custom, "M2").mkdirs()
        val list = YsmModelLibrary.list(custom)
        assertEquals(listOf("M1", "M2"), list.map { it.name })
        assertTrue(list.first { it.name == "M1" }.hasManifest)
        assertFalse(YsmModelLibrary.delete(custom, "../custom"))
        assertFalse(YsmModelLibrary.delete(custom, "missing"))
        assertTrue(YsmModelLibrary.delete(custom, "M1"))
        assertEquals(listOf("M2"), YsmModelLibrary.list(custom).map { it.name })
    }

    @Test
    fun `resolve model name follows policy`() {
        val taken = setOf("model", "model_2")
        assertEquals("Model_3", YsmModelLibrary.resolveModelName("Model", taken, YsmDuplicatePolicy.RENAME))
        assertEquals(null, YsmModelLibrary.resolveModelName("Model", taken, YsmDuplicatePolicy.REUSE))
        assertEquals("Fresh", YsmModelLibrary.resolveModelName("Fresh", taken, YsmDuplicatePolicy.REUSE))
    }
}
