package com.russoviller.cryogenic.ui.settings

import android.app.Application
import android.graphics.Bitmap
import com.russoviller.cryogenic.bridge.CursorShape
import com.russoviller.cryogenic.ui.screens.content.settings.SetasAutoInstall
import com.russoviller.cryogenic.ui.screens.content.settings.SetasTarget
import com.russoviller.cryogenic.ui.screens.content.settings.applySetas
import com.russoviller.cryogenic.ui.screens.content.settings.classifySetas
import com.russoviller.cryogenic.ui.screens.content.settings.readSetasZip
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Pack de setas baixado pelo site: reconhecido pelo download e posto em cada tipo de seta. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SetasAutoInstallTest {
    private val names = mapOf(
        "6c24c665bde4efc5166fe06fc4394471" to CursorShape.Arrow, "9c9caa441b225439d2f1dbd3dc5e502d" to CursorShape.Hand,
        "138daa72d9b1259fcea4c2f9036f90f0" to CursorShape.IBeam, "1fb3365070e97249ce185e842057d8f4" to CursorShape.CrossHair,
        "8baab25a49f4db8c587b3c680d870e0f" to CursorShape.ResizeNS, "6662c8caa21dd049d5bcb85a88623b73" to CursorShape.ResizeEW,
        "ae707f309e4d64ff3b3bf9349d263e0f" to CursorShape.ResizeAll, "3c05433e99da09415a6fbe7801e76124" to CursorShape.NotAllowed
    )

    @Test
    fun knowsWhichDownloadIsAPack() {
        val asset = "https://release-assets.githubusercontent.com/github-production-release-asset/1/2?x=y"
        val link = "https://github.com/RussoViller/Setinhas-Animadas/releases/download/Jinhsi/Jinhsi.zip"
        assertTrue(SetasAutoInstall.isPack("Jinhsi.zip", asset, link, "inicio"))
        assertTrue(SetasAutoInstall.isPack("Jinhsi.zip", asset, null, "setas"))
        assertFalse(SetasAutoInstall.isPack("Wallpapers.zip", asset, "https://github.com/RussoViller/Outro/releases/download/a/b.zip", "wall"))
        assertFalse(SetasAutoInstall.isPack("Preset.cryo", asset, link, "setas"))
    }

    @Test
    fun everyCursorGoesToItsPlace() {
        val png = ByteArrayOutputStream().also { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val zip = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { z ->
                names.keys.forEach { z.putNextEntry(ZipEntry("Jinhsi/$it.png")); z.write(png); z.closeEntry() }
                z.putNextEntry(ZipEntry("Jinhsi/leia.txt")); z.write("oi".toByteArray()); z.closeEntry()
            }
        }.toByteArray()
        val map = classifySetas(readSetasZip(zip.inputStream()))
        assertEquals(names.values.toSet(), map.keys)
        names.forEach { (n, shape) -> assertTrue(map.getValue(shape).name.contains(n)) }
        val dir = File.createTempFile("setas", "").apply { delete(); mkdirs() }
        assertEquals(8, applySetas(map, names.values.map { SetasTarget(it, "", File(dir, it.name)) }))
        assertArrayEquals(png, File(dir, CursorShape.Arrow.name).readBytes())
        dir.deleteRecursively()
    }
}
