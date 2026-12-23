package com.israadev.nuxlauncher

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.extension.HudProfile
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.themes.PresetComponent
import com.israadev.nuxlauncher.core.themes.PresetError
import com.israadev.nuxlauncher.core.themes.PresetFormat
import com.israadev.nuxlauncher.core.themes.PresetKind
import com.israadev.nuxlauncher.core.themes.PresetPackage
import com.israadev.nuxlauncher.core.themes.PresetReadResult
import com.israadev.nuxlauncher.core.themes.PresetSettings
import com.israadev.nuxlauncher.core.themes.PresetWriteResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Uji format paket preset .ejtheme / .ejconf: tulis-baca, batas ukuran, nama entri aman,
 * versi manifest, kolom tak dikenal, dan penerapan nilai ke pengaturan.
 */
class PresetPackageTest {

    @get:Rule
    val tmp = TemporaryFolder()

    // --- Bantu -------------------------------------------------------------------------------

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun manifest(
        version: Int = PresetFormat.VERSION,
        schema: String = PresetFormat.SCHEMA,
        kind: String = "theme",
        components: List<String> = listOf("glass"),
        extra: String = ""
    ): ByteArray = ("{\"schema\":\"$schema\",\"version\":$version,\"kind\":\"$kind\"," +
        "\"createdAt\":1,\"components\":${components.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }}" +
        (if (extra.isEmpty()) "" else ",$extra") + "}").toByteArray(Charsets.UTF_8)

    private fun payload(json: String = "{\"glassLevel\":\"full\"}"): ByteArray = json.toByteArray(Charsets.UTF_8)

    private fun obj(json: String): JsonObject = JsonParser.parseString(json).asJsonObject

    private fun decode(bytes: ByteArray): PresetReadResult = PresetPackage.decode(bytes, PresetSettings::isValidPayload)

    private fun errorOf(result: PresetReadResult): PresetError {
        assertTrue("harus gagal, ternyata $result", result is PresetReadResult.Failed)
        return (result as PresetReadResult.Failed).error
    }

    private fun bytesOf(result: PresetWriteResult): ByteArray {
        assertTrue("harus berhasil, ternyata $result", result is PresetWriteResult.Ok)
        return (result as PresetWriteResult.Ok).bytes
    }

    private val sampleHud = HudProfile(
        id = "hud_uji01",
        name = "Profil uji",
        elements = listOf(
            HudElement(id = "fps", kind = "fps", xPercent = 10f, yPercent = 20f),
            HudElement(id = "tombol_lompat", kind = "control:jump", xPercent = 70f, yPercent = 80f)
        ),
        updatedAt = 123L
    )

    // --- Tulis-baca --------------------------------------------------------------------------

    @Test
    fun `tema bolak-balik dengan glass dan wallpaper`() {
        val payloads = mapOf(
            PresetComponent.GLASS to obj("{\"glassLevel\":\"full\"}"),
            PresetComponent.WALLPAPER to obj("{\"bgPreset\":\"ellen\",\"bgDim\":40}")
        )
        val encoded = bytesOf(PresetPackage.encode(PresetKind.THEME, payloads, createdAt = 7L))
        val read = decode(encoded)
        assertTrue(read is PresetReadResult.Ok)
        val ok = read as PresetReadResult.Ok
        assertEquals(PresetKind.THEME, ok.manifest.kind)
        assertEquals(7L, ok.manifest.createdAt)
        assertEquals(listOf(PresetComponent.GLASS, PresetComponent.WALLPAPER), ok.manifest.components)
        assertEquals("full", ok.payloads.getValue(PresetComponent.GLASS).get("glassLevel").asString)
        assertEquals("ellen", ok.payloads.getValue(PresetComponent.WALLPAPER).get("bgPreset").asString)
    }

    @Test
    fun `konfigurasi dengan HUD yang sah`() {
        val hud = PresetSettings.capture(LauncherSettings(), PresetComponent.HUD, sampleHud)!!
        val payloads = mapOf(
            PresetComponent.HUD to hud,
            PresetComponent.JAVA to obj("{\"ramMb\":2048}")
        )
        val read = decode(bytesOf(PresetPackage.encode(PresetKind.CONFIG, payloads)))
        assertTrue(read is PresetReadResult.Ok)
        val profile = PresetSettings.hudFrom((read as PresetReadResult.Ok).payloads)
        assertNotNull(profile)
        assertEquals("hud_uji01", profile!!.id)
        assertEquals(2, profile.elements.size)
    }

    @Test
    fun `pilihan kosong ditolak saat menulis`() {
        val result = PresetPackage.encode(PresetKind.CONFIG, emptyMap())
        assertTrue(result is PresetWriteResult.Failed)
        assertEquals(PresetError.EMPTY_SELECTION, (result as PresetWriteResult.Failed).error)
    }

    @Test
    fun `tulis ke berkas atomik lalu baca kembali`() {
        val target = tmp.newFile("paket.ejtheme")
        val payloads = mapOf(PresetComponent.GLASS to obj("{\"glassLevel\":\"light\"}"))
        val written = PresetPackage.writeAtomic(target, PresetKind.THEME, payloads)
        assertTrue(written is PresetWriteResult.Ok)
        assertTrue(target.isFile)
        assertFalse(java.io.File(target.parentFile, target.name + ".tmp").exists())
        val read = PresetPackage.readFile(target)
        assertTrue(read is PresetReadResult.Ok)
        assertEquals(PresetKind.THEME, (read as PresetReadResult.Ok).manifest.kind)
    }

    @Test
    fun `tulis ulang berkas yang sudah ada mengganti isinya`() {
        val target = tmp.newFile("paket.ejconf")
        PresetPackage.writeAtomic(
            target, PresetKind.CONFIG,
            mapOf(PresetComponent.JAVA to obj("{\"ramMb\":1024}"))
        )
        PresetPackage.writeAtomic(
            target, PresetKind.CONFIG,
            mapOf(PresetComponent.JAVA to obj("{\"ramMb\":4096}"))
        )
        val read = PresetPackage.readFile(target) as PresetReadResult.Ok
        assertEquals(4096, read.payloads.getValue(PresetComponent.JAVA).get("ramMb").asInt)
    }

    // --- Validasi manifest -------------------------------------------------------------------

    @Test
    fun `versi manifest yang lebih baru ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(version = PresetFormat.VERSION + 1),
            "payload/glass.json" to payload()
        )
        assertEquals(PresetError.UNSUPPORTED_VERSION, errorOf(decode(bytes)))
    }

    @Test
    fun `skema manifest yang salah ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(schema = "paket.lain"),
            "payload/glass.json" to payload()
        )
        assertEquals(PresetError.INVALID_MANIFEST, errorOf(decode(bytes)))
    }

    @Test
    fun `manifest tanpa berkas manifest ditolak`() {
        val bytes = zipOf("payload/glass.json" to payload())
        assertEquals(PresetError.MISSING_MANIFEST, errorOf(decode(bytes)))
    }

    @Test
    fun `komponen ganda di manifest ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(components = listOf("glass", "glass")),
            "payload/glass.json" to payload()
        )
        assertEquals(PresetError.INVALID_MANIFEST, errorOf(decode(bytes)))
    }

    @Test
    fun `kolom manifest yang tidak dikenal diabaikan`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(extra = "\"penulis\":\"ellen\",\"versiBaru\":99"),
            "payload/glass.json" to payload()
        )
        assertTrue(decode(bytes) is PresetReadResult.Ok)
    }

    @Test
    fun `versi manifest bukan angka ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to "{\"schema\":\"${PresetFormat.SCHEMA}\",\"version\":\"1\",\"kind\":\"theme\",\"components\":[\"glass\"]}".toByteArray(),
            "payload/glass.json" to payload()
        )
        assertEquals(PresetError.INVALID_MANIFEST, errorOf(decode(bytes)))
    }

    // --- Entri aman dan lengkap --------------------------------------------------------------

    @Test
    fun `nama entri jalur keluar folder ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(),
            "payload/../../evil.json" to payload()
        )
        assertEquals(PresetError.UNSAFE_ENTRY, errorOf(decode(bytes)))
    }

    @Test
    fun `entri yang tidak dikenal ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(),
            "payload/glass.json" to payload(),
            "catatan.txt" to "halo".toByteArray()
        )
        assertEquals(PresetError.UNKNOWN_ENTRY, errorOf(decode(bytes)))
    }

    @Test
    fun `komponen yang tercatat tanpa payload ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(components = listOf("glass", "java")),
            "payload/glass.json" to payload()
        )
        assertEquals(PresetError.MISSING_PAYLOAD, errorOf(decode(bytes)))
    }

    @Test
    fun `payload yang tidak tercatat di manifest ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(components = listOf("glass")),
            "payload/glass.json" to payload(),
            "payload/java.json" to "{\"ramMb\":2048}".toByteArray()
        )
        assertEquals(PresetError.UNDECLARED_PAYLOAD, errorOf(decode(bytes)))
    }

    @Test
    fun `payload yang bukan objek JSON ditolak`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(),
            "payload/glass.json" to "[1,2,3]".toByteArray()
        )
        assertEquals(PresetError.INVALID_PAYLOAD, errorOf(decode(bytes)))
    }

    @Test
    fun `payload ditolak oleh pemeriksa isi`() {
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(),
            "payload/glass.json" to "{\"glassLevel\":\"super\"}".toByteArray()
        )
        assertEquals(PresetError.INVALID_PAYLOAD, errorOf(decode(bytes)))
    }

    // --- Batas ukuran ------------------------------------------------------------------------

    @Test
    fun `berkas paket terlalu besar ditolak`() {
        val bytes = ByteArray(PresetFormat.MAX_PACKAGE_BYTES.toInt() + 1)
        assertEquals(PresetError.PACKAGE_TOO_LARGE, errorOf(PresetPackage.decode(bytes)))
    }

    @Test
    fun `entri yang membengkak setelah dekompresi ditolak`() {
        val big = ByteArray(PresetFormat.MAX_ENTRY_BYTES.toInt() + 1) { 'a'.code.toByte() }
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(),
            "payload/glass.json" to big
        )
        assertEquals(PresetError.ENTRY_TOO_LARGE, errorOf(decode(bytes)))
    }

    @Test
    fun `total hasil dekompresi dibatasi`() {
        // Lima payload masing-masing di bawah batas entri, tetapi totalnya melewati batas paket.
        val each = ByteArray((PresetFormat.MAX_TOTAL_UNCOMPRESSED_BYTES / 5 + 10).toInt()) { 'a'.code.toByte() }
        val all = PresetComponent.entries.map { it.id }
        val bytes = zipOf(
            PresetFormat.MANIFEST_ENTRY to manifest(components = all),
            "payload/hud.json" to each,
            "payload/glass.json" to each,
            "payload/renderer.json" to each,
            "payload/java.json" to each,
            "payload/wallpaper.json" to each
        )
        assertEquals(PresetError.ENTRY_TOO_LARGE, errorOf(decode(bytes)))
    }

    @Test
    fun `bukan zip ditolak`() {
        assertEquals(PresetError.NOT_A_ZIP, errorOf(decode("halo dunia".toByteArray())))
        assertEquals(PresetError.NOT_A_ZIP, errorOf(decode(ByteArray(0))))
    }

    // --- Nama berkas -------------------------------------------------------------------------

    @Test
    fun `ekstensi menentukan jenis paket`() {
        assertEquals(PresetKind.THEME, PresetFormat.kindForFileName("ellen.ejtheme"))
        assertEquals(PresetKind.CONFIG, PresetFormat.kindForFileName("simpan.EJCONF"))
        assertNull(PresetFormat.kindForFileName("ellen.zip"))
        assertEquals("ellenjoe.ejtheme", PresetFormat.fileName(PresetKind.THEME))
        assertEquals("ellenjoe.ejconf", PresetFormat.fileName(PresetKind.CONFIG))
    }

    // --- Penerapan ke pengaturan -------------------------------------------------------------

    @Test
    fun `nilai tema diterapkan ke pengaturan`() {
        val base = LauncherSettings()
        val applied = PresetSettings.applyToSettings(
            base,
            mapOf(
                PresetComponent.GLASS to obj("{\"glassLevel\":\"full\"}"),
                PresetComponent.RENDERER to obj(
                    "{\"selectedRenderer\":\"zink\",\"vulkanDriver\":\"turnip\",\"graphicsApi\":\"vulkan\"}"
                ),
                PresetComponent.JAVA to obj(
                    "{\"ramMb\":3072,\"initialHeapMb\":512,\"customJvmArgs\":\"-XX:+UseSerialGC\",\"defaultJavaRuntime\":\"jre-17\"}"
                ),
                PresetComponent.WALLPAPER to obj(
                    "{\"bgPreset\":\"ender\",\"bgDim\":70,\"homeBgSound\":true,\"homeBgVolume\":80}"
                )
            )
        )
        assertEquals("full", applied.glassLevel)
        assertEquals("zink", applied.selectedRenderer)
        assertEquals("turnip", applied.vulkanDriver)
        assertEquals("VULKAN", applied.graphicsApi)
        assertEquals(3072, applied.ramMb)
        assertEquals(512, applied.initialHeapMb)
        assertEquals("-XX:+UseSerialGC", applied.customJvmArgs)
        assertEquals("jre-17", applied.defaultJavaRuntime)
        assertEquals("ender", applied.bgPreset)
        assertEquals(70, applied.bgDim)
        assertTrue(applied.homeBgSound)
        assertEquals(80, applied.homeBgVolume)
    }

    @Test
    fun `payload parsial tidak mengubah nilai lain`() {
        val base = LauncherSettings(ramMb = 2048, bgPreset = "ellen", bgDim = 33)
        val applied = PresetSettings.applyToSettings(
            base,
            mapOf(PresetComponent.JAVA to obj("{\"ramMb\":1024}"))
        )
        assertEquals(1024, applied.ramMb)
        assertEquals("ellen", applied.bgPreset)
        assertEquals(33, applied.bgDim)
    }

    @Test
    fun `nilai di luar batas dijepit saat diterapkan`() {
        val applied = PresetSettings.applyToSettings(
            LauncherSettings(),
            mapOf(
                PresetComponent.JAVA to obj("{\"ramMb\":999999,\"initialHeapMb\":999999}"),
                PresetComponent.WALLPAPER to obj("{\"bgDim\":500,\"homeBgVolume\":-20}")
            )
        )
        assertEquals(PresetSettings.MAX_RAM_MB, applied.ramMb)
        assertEquals(PresetSettings.MAX_RAM_MB, applied.initialHeapMb)
        assertEquals(100, applied.bgDim)
        assertEquals(0, applied.homeBgVolume)
    }

    @Test
    fun `kolom payload yang tidak dikenal diabaikan`() {
        val payload = obj("{\"glassLevel\":\"light\",\"kilauBaru\":123,\"nested\":{\"x\":true}}")
        assertTrue(PresetSettings.isValidPayload(PresetComponent.GLASS, payload))
        val applied = PresetSettings.applyToSettings(LauncherSettings(), mapOf(PresetComponent.GLASS to payload))
        assertEquals("light", applied.glassLevel)
    }

    @Test
    fun `payload dengan jenis nilai salah ditolak`() {
        assertFalse(PresetSettings.isValidPayload(PresetComponent.GLASS, obj("{\"glassLevel\":1}")))
        assertFalse(PresetSettings.isValidPayload(PresetComponent.JAVA, obj("{\"ramMb\":\"banyak\"}")))
        assertFalse(
            PresetSettings.isValidPayload(
                PresetComponent.WALLPAPER,
                obj("{\"homeBgSound\":\"ya\"}")
            )
        )
        assertFalse(PresetSettings.isValidPayload(PresetComponent.HUD, obj("{\"id\":\"x\"}")))
    }

    @Test
    fun `capture hanya mengisi komponen yang punya data`() {
        val captured = PresetSettings.capture(
            LauncherSettings(),
            PresetComponent.entries,
            hudProfile = null
        )
        assertFalse(captured.containsKey(PresetComponent.HUD))
        assertTrue(captured.containsKey(PresetComponent.GLASS))
        assertTrue(captured.containsKey(PresetComponent.RENDERER))
        assertTrue(captured.containsKey(PresetComponent.JAVA))
        assertTrue(captured.containsKey(PresetComponent.WALLPAPER))
    }

    @Test
    fun `semua payload hasil capture lolos pemeriksaan`() {
        val captured = PresetSettings.capture(LauncherSettings(), PresetComponent.entries, sampleHud)
        for ((component, payload) in captured) {
            assertTrue("$component harus sah", PresetSettings.isValidPayload(component, payload))
        }
    }
}
