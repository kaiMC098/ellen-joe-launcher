package com.israadev.nuxlauncher.assistant2d

import com.israadev.nuxlauncher.core.assistant2d.AssistantAssetRegistry
import com.israadev.nuxlauncher.core.assistant2d.AssistantEmotion
import com.israadev.nuxlauncher.core.assistant2d.AssistantPackFiles
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Peta (seragam, emosi) → nama drawable dan jalur berkas lokal, plus rantai cadangannya. */
class AssistantAssetRegistryTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var root: File

    @Before
    fun setUp() {
        root = temp.newFolder("assistant_2d")
    }

    private fun write(relative: String): File {
        val file = File(root, relative)
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(1, 2, 3))
        return file
    }

    @Test
    fun `every outfit and emotion maps to its own drawable name`() {
        val names = mutableSetOf<String>()
        for (outfit in EllenOutfit.entries) {
            for (emotion in AssistantEmotion.entries) {
                val name = AssistantAssetRegistry.drawableName(outfit, emotion)
                assertEquals("ellen_${outfit.id}_${emotion.id}", name)
                assertTrue("duplicate name $name", names.add(name))
            }
        }
    }

    @Test
    fun `fallback chain goes from specific to base placeholder`() {
        val chain = AssistantAssetRegistry.fallbackChain(EllenOutfit.SHARK_NIGHT, AssistantEmotion.THINKING)
        assertEquals("ellen_shark_night_thinking", chain.first())
        assertTrue(chain.contains("ellen_shark_night_idle"))
        assertTrue(chain.contains("ellen_maid_default_thinking"))
        assertEquals(AssistantAssetRegistry.BASE_DRAWABLE, chain.last())
        assertEquals(chain.size, chain.distinct().size)
    }

    @Test
    fun `local candidates prefer exact emotion then idle, png then webp`() {
        assertEquals(
            listOf(
                "school_casual/ready.png",
                "school_casual/ready.webp",
                "school_casual/idle.png",
                "school_casual/idle.webp"
            ),
            AssistantAssetRegistry.localCandidates(EllenOutfit.SCHOOL_CASUAL, AssistantEmotion.READY)
        )
    }

    @Test
    fun `resolveLocal finds the exact png first`() {
        write("maid_default/thinking.png")
        write("maid_default/idle.webp")
        val found = AssistantAssetRegistry.resolveLocal(root, EllenOutfit.MAID_DEFAULT, AssistantEmotion.THINKING)
        assertNotNull(found)
        assertEquals("maid_default/thinking.png", found?.relativePath)
    }

    @Test
    fun `resolveLocal falls back to idle when the emotion is missing`() {
        write("maid_default/idle.webp")
        val found = AssistantAssetRegistry.resolveLocal(root, EllenOutfit.MAID_DEFAULT, AssistantEmotion.ALERT)
        assertEquals("maid_default/idle.webp", found?.relativePath)
    }

    @Test
    fun `resolveLocal ignores invalid files`() {
        write("maid_default/thinking.jpg")
        assertNull(AssistantAssetRegistry.resolveLocal(root, EllenOutfit.MAID_DEFAULT, AssistantEmotion.THINKING))
    }

    @Test
    fun `listLocalAssets keeps only valid files and sorts them`() {
        write("shark_night/idle.png")
        write("maid_default/ready.webp")
        write("maid_default/bad.jpg")
        val list = AssistantAssetRegistry.listLocalAssets(root)
        assertEquals(listOf("maid_default/ready.webp", "shark_night/idle.png"), list.map { it.relativePath })
    }

    @Test
    fun `custom root lives under filesDir`() {
        val filesDir = temp.newFolder("files")
        assertEquals(File(filesDir, "assistant_2d"), AssistantAssetRegistry.customRoot(filesDir))
        assertTrue(AssistantAssetRegistry.ensureCustomRoot(filesDir).isDirectory)
    }

    @Test
    fun `registry reports invalid reason for a bad extension`() {
        val bad = write("maid_default/idle.txt")
        val result = AssistantPackFiles.validate(root, bad)
        assertEquals(
            AssistantPackFiles.Reason.BAD_EXTENSION,
            (result as AssistantPackFiles.Result.Invalid).reason
        )
    }
}
