package com.israadev.nuxlauncher.assistant2d

import com.israadev.nuxlauncher.core.assistant2d.AssistantPackFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files

/**
 * Validasi jalur paket gambar pengguna: hanya PNG/WebP di dalam folder `assistant_2d`,
 * tanpa jalan keluar lewat `..`, symlink, nama aneh, atau berkas raksasa.
 */
class AssistantPackPathTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var root: File

    @Before
    fun setUp() {
        root = temp.newFolder("assistant_2d")
    }

    private fun write(relative: String, bytes: ByteArray = byteArrayOf(1, 2, 3)): File {
        val file = File(root, relative)
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        return file
    }

    private fun reasonOf(result: AssistantPackFiles.Result): AssistantPackFiles.Reason =
        (result as AssistantPackFiles.Result.Invalid).reason

    @Test
    fun `valid png and webp inside the root`() {
        val png = write("maid_default/idle.png")
        val webp = write("shark_night/thinking.webp")
        val pngResult = AssistantPackFiles.validate(root, png) as AssistantPackFiles.Result.Valid
        val webpResult = AssistantPackFiles.validate(root, webp) as AssistantPackFiles.Result.Valid
        assertEquals("maid_default/idle.png", pngResult.relativePath)
        assertEquals("shark_night/thinking.webp", webpResult.relativePath)
    }

    @Test
    fun `missing file is rejected`() {
        val result = AssistantPackFiles.validate(root, File(root, "maid_default/idle.png"))
        assertEquals(AssistantPackFiles.Reason.NOT_FOUND, reasonOf(result))
    }

    @Test
    fun `directory is not a file`() {
        val dir = File(root, "maid_default/idle.png")
        assertTrue(dir.mkdirs())
        assertEquals(AssistantPackFiles.Reason.NOT_A_FILE, reasonOf(AssistantPackFiles.validate(root, dir)))
    }

    @Test
    fun `path traversal outside the root is rejected`() {
        val outside = temp.newFile("evil.png").apply { writeBytes(byteArrayOf(1)) }
        val sneaky = File(root, "../evil.png")
        assertEquals(AssistantPackFiles.Reason.OUTSIDE_ROOT, reasonOf(AssistantPackFiles.validate(root, sneaky)))
        assertEquals(AssistantPackFiles.Reason.OUTSIDE_ROOT, reasonOf(AssistantPackFiles.validate(root, outside)))
    }

    @Test
    fun `only png and webp extensions are allowed`() {
        assertEquals(
            AssistantPackFiles.Reason.BAD_EXTENSION,
            reasonOf(AssistantPackFiles.validate(root, write("maid_default/idle.jpg")))
        )
        assertEquals(
            AssistantPackFiles.Reason.BAD_EXTENSION,
            reasonOf(AssistantPackFiles.validate(root, write("maid_default/idle.gif")))
        )
    }

    @Test
    fun `uppercase extension is rejected`() {
        val result = AssistantPackFiles.validate(root, write("maid_default/idle.PNG"))
        assertTrue(
            "expected name/extension rejection, got $result",
            reasonOf(result) == AssistantPackFiles.Reason.BAD_NAME ||
                reasonOf(result) == AssistantPackFiles.Reason.BAD_EXTENSION
        )
    }

    @Test
    fun `hidden names are rejected`() {
        assertEquals(
            AssistantPackFiles.Reason.BAD_NAME,
            reasonOf(AssistantPackFiles.validate(root, write(".secret/idle.png")))
        )
        assertEquals(
            AssistantPackFiles.Reason.BAD_NAME,
            reasonOf(AssistantPackFiles.validate(root, write("maid_default/.hidden.png")))
        )
    }

    @Test
    fun `deeper than two segments is rejected`() {
        assertEquals(
            AssistantPackFiles.Reason.TOO_DEEP,
            reasonOf(AssistantPackFiles.validate(root, write("a/b/idle.png")))
        )
    }

    @Test
    fun `empty file is rejected`() {
        assertEquals(
            AssistantPackFiles.Reason.EMPTY,
            reasonOf(AssistantPackFiles.validate(root, write("maid_default/empty.png", ByteArray(0))))
        )
    }

    @Test
    fun `file above the size limit is rejected`() {
        val file = write("maid_default/big.webp")
        RandomAccessFile(file, "rw").use { it.setLength(AssistantPackFiles.MAX_BYTES + 1) }
        assertEquals(AssistantPackFiles.Reason.TOO_LARGE, reasonOf(AssistantPackFiles.validate(root, file)))
    }

    @Test
    fun `symlink is rejected when the platform supports it`() {
        val target = write("maid_default/real.png")
        val link = File(root, "maid_default/link.png")
        try {
            Files.createSymbolicLink(link.toPath(), target.toPath())
        } catch (_: Throwable) {
            return // Platform tanpa symlink (mis. Windows tanpa izin): tidak ada yang bisa diuji.
        }
        assertEquals(AssistantPackFiles.Reason.UNSAFE_PATH, reasonOf(AssistantPackFiles.validate(root, link)))
    }
}
