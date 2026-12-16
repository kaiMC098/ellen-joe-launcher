package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.AppFileManager
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.data.InstalledVersionKind
import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.decodeAppSettings
import com.ellenjoe.launcher.data.encodeAppSettings
import com.ellenjoe.launcher.data.decodePlayerProfiles
import com.ellenjoe.launcher.data.decodeProfileExportJson
import com.ellenjoe.launcher.data.encodePlayerProfiles
import com.ellenjoe.launcher.data.encodeProfileExportJson
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.data.formatRamGB
import com.ellenjoe.launcher.data.suggestedJavaRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ModelsTest {

    @Test
    fun javaRuntimeMatchesMinecraftEra() {
        assertEquals("Java 21", suggestedJavaRuntime("1.21.4"))
        assertEquals("Java 21", suggestedJavaRuntime("1.21.1"))
        assertEquals("Java 21", suggestedJavaRuntime("1.20.6"))
        assertEquals("Java 17", suggestedJavaRuntime("1.20.1"))
        assertEquals("Java 17", suggestedJavaRuntime("1.19.4"))
        assertEquals("Java 17", suggestedJavaRuntime("1.18.2"))
        assertEquals("Java 17", suggestedJavaRuntime("1.17.1"))
        assertEquals("Java 8", suggestedJavaRuntime("1.16.5"))
        assertEquals("Java 8", suggestedJavaRuntime("1.12.2"))
    }

    @Test
    fun ramFormattingHasNoDoubleUnit() {
        assertEquals("2 GB", formatRamGB(2f))
        assertEquals("2.5 GB", formatRamGB(2.5f).replace(',', '.'))
        assertTrue(formatRamGB(4f).count { it == 'G' } == 1)
    }

    @Test
    fun byteFormattingScales() {
        assertEquals("512 B", formatBytes(512))
        assertTrue(formatBytes(2048).startsWith("2"))
        assertTrue(formatBytes(5L * 1024 * 1024).contains("MB"))
    }

    @Test
    fun profileJsonRoundTripsLoaderVersionPin() {
        val profiles = listOf(
            PlayerProfile(
                "Sinh Tồn \"Bạn Bè\"", "1.21.4", "fabric", 3.5f, "OpenGL ES", "ellen",
                loaderVersion = "0.16.14"
            ),
            PlayerProfile("Chưa ghim", "1.20.1", "forge", 2f, "Vulkan (Zink)", "grass")
        )
        val encoded = encodePlayerProfiles(profiles)
        // JSON ghi rõ cả bản ghim lẫn trường rỗng (đọc lại không bị thiếu khoá).
        assertTrue(encoded.contains("\"loaderVersion\":\"0.16.14\""))
        assertTrue(encoded.contains("\"loaderVersion\":\"\""))
        assertEquals(profiles, decodePlayerProfiles(encoded))
        // Đọc lại lần hai vẫn nguyên vẹn (không trôi dữ liệu qua round-trip).
        assertEquals(profiles, decodePlayerProfiles(encodePlayerProfiles(decodePlayerProfiles(encoded))))
    }

    @Test
    fun profileJsonFromBeforePhase7DefaultsLoaderVersionToLatest() {
        // JSON cũ đúng định dạng org.json trước Phase 7: không có trường loaderVersion.
        val legacy = """[{"name":"Hồ sơ Ellen","version":"1.21.4","loader":"fabric",""" +
            """"ramGB":2.0,"renderer":"OpenGL ES","wallpaperPreset":"ellen"}]"""
        val decoded = decodePlayerProfiles(legacy)
        assertEquals(1, decoded.size)
        assertEquals("Hồ sơ Ellen", decoded[0].name)
        assertEquals("", decoded[0].loaderVersion)
        assertEquals(2f, decoded[0].ramGB)

        // Thiếu vài trường khác cũng rơi về mặc định như bản org.json cũ (optString/optDouble).
        val sparse = """[{"name":"X"}]"""
        val sparseDecoded = decodePlayerProfiles(sparse)
        assertEquals(1, sparseDecoded.size)
        assertEquals("1.21.4", sparseDecoded[0].version)
        assertEquals("fabric", sparseDecoded[0].loader)
        assertEquals("", sparseDecoded[0].loaderVersion)
    }

    @Test
    fun profileJsonDecodeRejectsGarbageAsEmpty() {
        assertEquals(emptyList<PlayerProfile>(), decodePlayerProfiles(null))
        assertEquals(emptyList<PlayerProfile>(), decodePlayerProfiles("  "))
        assertEquals(emptyList<PlayerProfile>(), decodePlayerProfiles("không phải json"))
        assertEquals(emptyList<PlayerProfile>(), decodePlayerProfiles("[]"))
        assertEquals(emptyList<PlayerProfile>(), encodePlayerProfiles(emptyList()).let { decodePlayerProfiles(it) })
    }

    @Test
    fun appSettingsJsonRoundTripsPhase8CtlOffsets() {
        val settings = AppSettings(
            selectedVersion = "1.20.1",
            ctlSize = 66,
            touchSensitivity = 7,
            joyOffsetX = 0.25f,
            joyOffsetY = -0.5f,
            btnOffsetX = -0.75f,
            btnOffsetY = 0.125f
        )
        val encoded = encodeAppSettings(settings)
        assertTrue(encoded.contains("\"joyOffsetX\":0.25"))
        assertTrue(encoded.contains("\"btnOffsetY\":0.125"))
        val decoded = decodeAppSettings(encoded)
        assertEquals(settings, decoded)
        assertEquals(0.25f, decoded.joyOffsetX, 0f)
        assertEquals(-0.5f, decoded.joyOffsetY, 0f)
        assertEquals(-0.75f, decoded.btnOffsetX, 0f)
        assertEquals(0.125f, decoded.btnOffsetY, 0f)
        // Đọc lại lần hai vẫn nguyên vẹn.
        assertEquals(settings, decodeAppSettings(encodeAppSettings(decoded)))
    }

    @Test
    fun appSettingsJsonFromBeforePhase8DefaultsOffsetsToZero() {
        // JSON cũ kiểu org.json trước Phase 8: không có bốn trường offset.
        val legacy = """{"selectedVersion":"1.20.1","ctlSize":66,"touchSensitivity":8,""" +
            """"keyMap":{"Nhảy":"Space"}}"""
        val decoded = decodeAppSettings(legacy)
        assertEquals("1.20.1", decoded.selectedVersion)
        assertEquals(66, decoded.ctlSize)
        assertEquals(8, decoded.touchSensitivity)
        assertEquals(0f, decoded.joyOffsetX, 0f)
        assertEquals(0f, decoded.joyOffsetY, 0f)
        assertEquals(0f, decoded.btnOffsetX, 0f)
        assertEquals(0f, decoded.btnOffsetY, 0f)
        // keyMap thiếu phím thì giữ mặc định như đường org.json cũ; thiếu
        // trường khác (vd joySide) cũng rơi về mặc định.
        assertEquals("Space", decoded.keyMap["Nhảy"])
        assertEquals("W", decoded.keyMap["Tiến"])
        assertEquals("left", decoded.joySide)
        assertEquals(5, AppSettings().touchSensitivity)
    }

    @Test
    fun appSettingsJsonClampsOutOfRangeOffsetsAndRejectsGarbage() {
        val decoded = decodeAppSettings(
            """{"joyOffsetX":5.0,"joyOffsetY":-3.0,"btnOffsetX":0.5}"""
        )
        assertEquals(1f, decoded.joyOffsetX, 0f)
        assertEquals(-1f, decoded.joyOffsetY, 0f)
        assertEquals(0.5f, decoded.btnOffsetX, 0f)
        assertEquals(0f, decoded.btnOffsetY, 0f)
        assertEquals(AppSettings(), decodeAppSettings(null))
        assertEquals(AppSettings(), decodeAppSettings("  "))
        assertEquals(AppSettings(), decodeAppSettings("không phải json"))
    }

    @Test
    fun profileJsonRoundTripsJvmArgsAndQuickPlayServer() {
        val profiles = listOf(
            PlayerProfile(
                "Chơi Với Bạn", "1.21.4", "fabric", 3f, "Vulkan (Zink)", "ellen",
                loaderVersion = "0.16.14",
                jvmArgs = "-Dfile.encoding=UTF-8 -XX:+UseG1GC",
                serverAddress = "play.example.net:25565"
            ),
            PlayerProfile("Vào Menu Chính", "1.20.1", "forge", 2f, "OpenGL ES", "grass")
        )
        val encoded = encodePlayerProfiles(profiles)
        assertTrue(encoded.contains("\"jvmArgs\":\"-Dfile.encoding=UTF-8 -XX:+UseG1GC\""))
        assertTrue(encoded.contains("\"serverAddress\":\"play.example.net:25565\""))
        assertTrue(encoded.contains("\"jvmArgs\":\"\""))
        assertTrue(encoded.contains("\"serverAddress\":\"\""))
        assertEquals(profiles, decodePlayerProfiles(encoded))
        assertEquals(profiles, decodePlayerProfiles(encodePlayerProfiles(decodePlayerProfiles(encoded))))
    }

    @Test
    fun profileJsonFromBeforePhase9DefaultsJvmArgsAndServerToEmpty() {
        // JSON cũ trước Phase 9: có loaderVersion (Phase 7) nhưng chưa có jvmArgs/serverAddress.
        val legacy = """[{"name":"Hồ sơ Ellen","version":"1.21.4","loader":"fabric",""" +
            """"ramGB":2.0,"renderer":"OpenGL ES","wallpaperPreset":"ellen",""" +
            """"loaderVersion":"0.16.14"}]"""
        val decoded = decodePlayerProfiles(legacy)
        assertEquals(1, decoded.size)
        assertEquals("0.16.14", decoded[0].loaderVersion)
        assertEquals("", decoded[0].jvmArgs)
        assertEquals("", decoded[0].serverAddress)

        // JSON cũ hơn nữa (trước cả Phase 7) thiếu cả ba trường: đều rơi về rỗng.
        val older = """[{"name":"X","version":"1.20.1"}]"""
        val olderDecoded = decodePlayerProfiles(older)
        assertEquals("", olderDecoded[0].loaderVersion)
        assertEquals("", olderDecoded[0].jvmArgs)
        assertEquals("", olderDecoded[0].serverAddress)
    }

    @Test
    fun profileJsonRoundTripsIsolatedFlag() {
        val profiles = listOf(
            PlayerProfile(
                "Cách Ly", "1.21.4", "fabric", 3f, "OpenGL ES", "ellen",
                loaderVersion = "0.16.14",
                jvmArgs = "-Dfile.encoding=UTF-8",
                serverAddress = "play.example.net:25565",
                isolated = true
            ),
            PlayerProfile("Dùng Chung", "1.20.1", "forge", 2f, "OpenGL ES", "grass")
        )
        val encoded = encodePlayerProfiles(profiles)
        // Luôn ghi cả hai giá trị để JSON trên đĩa tự mô tả rõ ràng.
        assertTrue(encoded.contains("\"isolated\":true"))
        assertTrue(encoded.contains("\"isolated\":false"))
        assertEquals(profiles, decodePlayerProfiles(encoded))
        assertEquals(profiles, decodePlayerProfiles(encodePlayerProfiles(decodePlayerProfiles(encoded))))

        // Zip xuất/nhập hồ sơ (Phase 12) cũng giữ nguyên cờ cách ly.
        val isolatedProfile = profiles[0]
        val exported = encodeProfileExportJson(isolatedProfile)
        assertTrue(exported.contains("\"isolated\":true"))
        assertEquals(isolatedProfile, decodeProfileExportJson(exported))
        val sharedProfile = profiles[1]
        assertTrue(encodeProfileExportJson(sharedProfile).contains("\"isolated\":false"))
        assertEquals(sharedProfile, decodeProfileExportJson(encodeProfileExportJson(sharedProfile)))
    }

    @Test
    fun profileJsonFromBeforePhase14DefaultsIsolatedToFalse() {
        // JSON cũ trước Phase 14: có đủ trường Phase 9 nhưng chưa có isolated ->
        // dùng thư mục gốc như trước, không tự cách ly dữ liệu cũ.
        val legacy = """[{"name":"Hồ sơ Ellen","version":"1.21.4","loader":"fabric",""" +
            """"ramGB":2.0,"renderer":"OpenGL ES","wallpaperPreset":"ellen",""" +
            """"loaderVersion":"0.16.14","jvmArgs":"","serverAddress":""}]"""
        val decoded = decodePlayerProfiles(legacy)
        assertEquals(1, decoded.size)
        assertFalse(decoded[0].isolated)
        assertEquals("0.16.14", decoded[0].loaderVersion)

        // JSON cũ hơn (trước cả Phase 7) và gói zip v1 thiếu trường cũng -> false.
        val older = decodePlayerProfiles("""[{"name":"X","version":"1.20.1"}]""")
        assertEquals(1, older.size)
        assertFalse(older[0].isolated)
        val fromZip = decodeProfileExportJson(
            """{"format":"ellen-profile","version":1,"profile":{"name":"X","version":"1.20.1"}}"""
        )!!
        assertFalse(fromZip.isolated)
        // Đọc JSON cũ xong ghi lại thì trường isolated có mặt với false (không trôi dữ liệu).
        assertTrue(encodePlayerProfiles(decoded).contains("\"isolated\":false"))
        assertEquals(decoded, decodePlayerProfiles(encodePlayerProfiles(decoded)))
    }

    @Test
    fun appSettingsJsonRoundTripsPhase9DriverSettings() {
        val settings = AppSettings(
            vulkanDriver = "org.example.fclturnip",
            zinkPreferSystemDriver = true,
            sfpewPluginLayer = true,
            sfpewRelaxedContext = true
        )
        val encoded = encodeAppSettings(settings)
        assertTrue(encoded.contains("\"vulkanDriver\":\"org.example.fclturnip\""))
        assertTrue(encoded.contains("\"zinkPreferSystemDriver\":true"))
        assertTrue(encoded.contains("\"sfpewPluginLayer\":true"))
        assertTrue(encoded.contains("\"sfpewRelaxedContext\":true"))
        assertEquals(settings, decodeAppSettings(encoded))

        // Driver đóng gói mặc định ghi đúng id Zalith; giá trị rác bị chuẩn hoá về mặc định.
        val defaults = decodeAppSettings(encodeAppSettings(AppSettings()))
        assertEquals("default turnip", defaults.vulkanDriver)
        assertEquals(false, defaults.zinkPreferSystemDriver)
        assertEquals(false, defaults.sfpewPluginLayer)
        assertEquals(false, defaults.sfpewRelaxedContext)
        assertEquals(
            "default turnip",
            decodeAppSettings("""{"vulkanDriver":"không phải driver"}""").vulkanDriver
        )
    }

    @Test
    fun appSettingsJsonFromBeforePhase9DefaultsDriverSettings() {
        // JSON cũ trước Phase 9: thiếu bốn trường driver -> đúng mặc định shim Zalith.
        val decoded = decodeAppSettings("""{"selectedVersion":"1.20.1","renderer":"ANGLE"}""")
        assertEquals("default turnip", decoded.vulkanDriver)
        assertEquals(false, decoded.zinkPreferSystemDriver)
        assertEquals(false, decoded.sfpewPluginLayer)
        assertEquals(false, decoded.sfpewRelaxedContext)
        assertEquals(decoded, decodeAppSettings(encodeAppSettings(decoded)))
    }

    @Test
    fun appSettingsJsonRoundTripsPhase10AccountSelection() {
        val settings = AppSettings(
            accountMode = "Microsoft",
            microsoftProfileId = "069a79f444e94726a5befca90e38aaf5",
            localUniqueUUID = "local-unique-1"
        )
        val encoded = encodeAppSettings(settings)
        assertTrue(encoded.contains("\"microsoftProfileId\":\"069a79f444e94726a5befca90e38aaf5\""))
        assertTrue(encoded.contains("\"localUniqueUUID\":\"local-unique-1\""))
        assertEquals(settings, decodeAppSettings(encoded))
        assertEquals(settings, decodeAppSettings(encodeAppSettings(decodeAppSettings(encoded))))

        // profileId dạng gạch/chữ hoa (vd từ API) được chuẩn hoá khi đọc/ghi;
        // localUniqueUUID chỉ trim khoảng trắng.
        val messy = decodeAppSettings(
            """{"microsoftProfileId":" 069A79F4-44E9-4726-A5BE-FCA90E38AAF5 ","localUniqueUUID":" abc "}"""
        )
        assertEquals("069a79f444e94726a5befca90e38aaf5", messy.microsoftProfileId)
        assertEquals("abc", messy.localUniqueUUID)

        // JSON cũ trước Phase 10 thiếu cả hai trường -> rỗng = chọn theo
        // hành vi cũ (Microsoft mới nhất còn hạn / offline theo tên).
        val legacy = decodeAppSettings("""{"selectedVersion":"1.20.1","accountMode":"Microsoft"}""")
        assertEquals("", legacy.microsoftProfileId)
        assertEquals("", legacy.localUniqueUUID)
        assertEquals(legacy, decodeAppSettings(encodeAppSettings(legacy)))
    }

    @Test
    fun downloadedContentListsTogglesAndDeletesRealFiles() {
        val root = Files.createTempDirectory("ellen-downloaded-content").toFile()
        try {
            fun write(folder: String, name: String, bytes: Int): File {
                val dir = File(root, folder).apply { mkdirs() }
                return File(dir, name).apply { writeBytes(ByteArray(bytes)) }
            }

            val modA = write("mods", "a-mod.jar", 3)
            val modBOff = write("mods", "b-mod.jar.disabled", 5)
            write("mods", "note.txt", 4) // không phải nội dung nạp được -> bỏ qua
            write("mods", "downloading.jar.part", 9) // tải dở -> bỏ qua
            File(root, "mods/dir.jar").mkdirs() // thư mục trùng tên jar -> bỏ qua

            val packZip = write("resourcepacks", "pack.zip", 4)
            val packOff = write("resourcepacks", "old.zip.disabled", 2)
            write("resourcepacks", "readme.txt", 6)
            File(root, "resourcepacks/folder.zip").mkdirs() // thư mục pack không liệt kê ở đường file

            val shader = write("shaderpacks", "s.zip", 7)

            val items = AppFileManager.listDownloadedContent(root)
            assertEquals(
                listOf("a-mod.jar", "b-mod.jar", "old.zip", "pack.zip", "s.zip"),
                items.map { it.displayName }
            )
            assertEquals(
                listOf("mods", "mods", "resourcepacks", "resourcepacks", "shaderpacks"),
                items.map { it.folderKey }
            )
            assertEquals(
                listOf("Mod", "Mod", "Resource pack", "Resource pack", "Shader"),
                items.map { it.kindLabel }
            )
            assertEquals(listOf(true, false, false, true, true), items.map { it.enabled })
            assertEquals(listOf(3L, 5L, 2L, 4L, 7L), items.map { it.sizeBytes })
            assertTrue(items.all { it.file.isFile })

            // Thư mục trống/chưa có con thư mục nào: danh sách rỗng, không ném lỗi.
            val empty = Files.createTempDirectory("ellen-downloaded-empty").toFile()
            try {
                assertTrue(AppFileManager.listDownloadedContent(empty).isEmpty())
                assertTrue(AppFileManager.listDownloadedContent(File(root, "không-có")).isEmpty())
            } finally {
                empty.deleteRecursively()
            }

            // Tắt mod: .jar -> .jar.disabled; bật lại: ngược lại. Cùng quy ước với pack .zip.
            val modAOff = AppFileManager.toggleDownloaded(modA)
            assertEquals("a-mod.jar.disabled", modAOff?.name)
            assertFalse(modA.exists())
            assertTrue(modAOff!!.isFile)
            assertFalse(AppFileManager.isDownloadedEnabled(modAOff))
            val modBackOn = AppFileManager.toggleDownloaded(modAOff)
            assertEquals("a-mod.jar", modBackOn?.name)
            assertTrue(modA.isFile)

            val packOffNow = AppFileManager.toggleDownloaded(packZip)
            assertEquals("pack.zip.disabled", packOffNow?.name)
            assertTrue(packOffNow!!.exists())
            val packBackOn = AppFileManager.setDownloadedEnabled(packOffNow, enabled = true)
            assertEquals("pack.zip", packBackOn?.name)

            // Đã đúng trạng thái yêu cầu: trả nguyên file, không đổi tên thừa đuôi.
            assertEquals(modA, AppFileManager.setDownloadedEnabled(modA, enabled = true))
            assertEquals("pack.zip", packBackOn?.name)
            assertEquals("s.zip", shader.name)

            // Chặn ghi đè: cả hai bản bật/tắt cùng tồn tại thì toggle trả null, giữ nguyên cả hai.
            val clashOn = write("mods", "clash.jar", 1)
            val clashOff = write("mods", "clash.jar.disabled", 1)
            assertEquals(null, AppFileManager.toggleDownloaded(clashOn))
            assertTrue(clashOn.exists() && clashOff.exists())

            // Xoá chỉ xoá file thật; thư mục không xoá qua đường này.
            assertTrue(AppFileManager.deleteDownloaded(modBOff))
            assertFalse(modBOff.exists())
            assertFalse(AppFileManager.deleteDownloaded(File(root, "mods/dir.jar")))
            assertTrue(File(root, "mods/dir.jar").isDirectory)
            assertEquals(null, AppFileManager.toggleDownloaded(File(root, "mods/dir.jar")))

            // Sau các thao tác, danh sách thấy đúng trạng thái mới nhất.
            val relisted = AppFileManager.listDownloadedContent(root)
            assertEquals(
                listOf("a-mod.jar", "clash.jar", "clash.jar", "old.zip", "pack.zip", "s.zip"),
                relisted.map { it.displayName }
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun installedVersionsListClassifiesSizesAndDeletesOnlyDirectChildren() {
        val root = Files.createTempDirectory("ellen-installed-versions").toFile()
        try {
            val versionsDir = File(root, "versions").apply { mkdirs() }
            val outsideDir = File(root, "outside").apply { mkdirs() }
            File(outsideDir, "keep.txt").writeBytes(ByteArray(3))

            fun write(dir: File, name: String, bytes: Int): File {
                dir.mkdirs()
                return File(dir, name).apply { writeBytes(ByteArray(bytes)) }
            }

            // Vanilla đủ file (jar + json + file cháu tính vào dung lượng).
            val vanillaDir = File(versionsDir, "1.20.1")
            write(vanillaDir, "1.20.1.jar", 100)
            write(vanillaDir, "1.20.1.json", 10)
            write(File(vanillaDir, "natives"), "x.bin", 5)
            // Vanilla phổ biến chưa có jar (mới tải json) vẫn là Vanilla.
            val vanillaNoJarDir = File(versionsDir, "1.19.4")
            write(vanillaNoJarDir, "1.19.4.json", 8)
            // Loader theo đúng quy ước Phase 4/5.
            write(File(versionsDir, "fabric-loader-0.16.14-1.21.4"), "fabric-loader-0.16.14-1.21.4.json", 20)
            write(File(versionsDir, "quilt-loader-0.27.1-1.21.3"), "quilt-loader-0.27.1-1.21.3.json", 6)
            write(File(versionsDir, "forge-47.2.0"), "forge-47.2.0.json", 9)
            write(File(versionsDir, "neoforge-21.1.77"), "neoforge-21.1.77.json", 30)
            write(File(versionsDir, "neoforge-21.1.77"), "neoforge-21.1.77.jar", 7)
            // Thư mục lạ không jar/json và thư mục tuỳ biến có jar.
            File(versionsDir, "stale-incomplete").mkdirs()
            write(File(versionsDir, "my-custom"), "my-custom.jar", 4)
            // File lẻ ở tầng versions/ không thành mục phiên bản.
            write(versionsDir, "loose.txt", 11)

            val items = AppFileManager.listInstalledVersions(versionsDir)
            assertEquals(
                listOf(
                    "1.19.4", "1.20.1", "fabric-loader-0.16.14-1.21.4", "forge-47.2.0",
                    "my-custom", "neoforge-21.1.77", "quilt-loader-0.27.1-1.21.3", "stale-incomplete"
                ),
                items.map { it.versionId }
            )
            val byId = items.associateBy { it.versionId }
            assertEquals(InstalledVersionKind.VANILLA, byId.getValue("1.20.1").kind)
            assertEquals(InstalledVersionKind.VANILLA, byId.getValue("1.19.4").kind)
            assertEquals(InstalledVersionKind.VANILLA, byId.getValue("my-custom").kind)
            assertEquals(InstalledVersionKind.FABRIC, byId.getValue("fabric-loader-0.16.14-1.21.4").kind)
            assertEquals(InstalledVersionKind.QUILT, byId.getValue("quilt-loader-0.27.1-1.21.3").kind)
            assertEquals(InstalledVersionKind.FORGE, byId.getValue("forge-47.2.0").kind)
            // Tiền tố loader thắng cả khi thư mục có jar.
            assertEquals(InstalledVersionKind.NEOFORGE, byId.getValue("neoforge-21.1.77").kind)
            assertEquals(InstalledVersionKind.UNKNOWN, byId.getValue("stale-incomplete").kind)

            assertTrue(byId.getValue("1.20.1").hasJar)
            assertTrue(byId.getValue("1.20.1").hasJson)
            assertEquals(115L, byId.getValue("1.20.1").sizeBytes)
            assertFalse(byId.getValue("1.19.4").hasJar)
            assertTrue(byId.getValue("1.19.4").hasJson)
            assertFalse(byId.getValue("fabric-loader-0.16.14-1.21.4").hasJar)
            assertTrue(byId.getValue("neoforge-21.1.77").hasJar)
            assertEquals(37L, byId.getValue("neoforge-21.1.77").sizeBytes)
            assertEquals(0L, byId.getValue("stale-incomplete").sizeBytes)
            assertTrue(items.all { it.lastModified > 0L })
            assertTrue(items.all { it.dir.isDirectory })

            // Nhận diện thuần: tiền tố rỗng sau dấu gạch không phải loader.
            assertEquals(
                InstalledVersionKind.UNKNOWN,
                AppFileManager.kindForInstalledVersion("forge-", hasJar = false)
            )
            assertEquals(
                InstalledVersionKind.UNKNOWN,
                AppFileManager.kindForInstalledVersion("fabric-loader-", hasJar = false)
            )
            assertEquals(
                InstalledVersionKind.VANILLA,
                AppFileManager.kindForInstalledVersion("1.21.4", hasJar = false)
            )
            assertEquals(
                InstalledVersionKind.UNKNOWN,
                AppFileManager.kindForInstalledVersion("thư-mục-lạ", hasJar = false)
            )

            // Thư mục versions chưa có: danh sách rỗng, không ném lỗi.
            assertTrue(AppFileManager.listInstalledVersions(File(root, "không-có")).isEmpty())

            // Chặn xoá bản đang dùng / loader được ghim (tập in-use do caller truyền).
            val inUse = setOf("1.20.1", "fabric-loader-0.16.14-1.21.4")
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "1.20.1", inUse))
            assertTrue(vanillaDir.isDirectory)
            assertEquals(
                null,
                AppFileManager.deleteInstalledVersionDir(versionsDir, "fabric-loader-0.16.14-1.21.4", inUse)
            )
            assertTrue(File(versionsDir, "fabric-loader-0.16.14-1.21.4").isDirectory)

            // Chặn mọi đường ra ngoài thư mục con trực tiếp.
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "", emptySet()))
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "  ", emptySet()))
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, ".", emptySet()))
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "..", emptySet()))
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "/", emptySet()))
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "../outside", emptySet()))
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "1.20.1/natives", emptySet()))
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "loose.txt", emptySet()))
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(versionsDir, "không-tồn-tại", emptySet()))
            assertTrue(outsideDir.isDirectory)
            assertTrue(File(outsideDir, "keep.txt").isFile)
            assertTrue(File(vanillaDir, "natives").isDirectory)
            assertTrue(File(versionsDir, "loose.txt").isFile)

            // Xoá đúng thư mục con được phép: trả dung lượng đã giải phóng.
            val freedNeoForge = AppFileManager.deleteInstalledVersionDir(
                versionsDir, "neoforge-21.1.77", inUse
            )
            assertTrue(freedNeoForge == 37L)
            assertFalse(File(versionsDir, "neoforge-21.1.77").exists())
            assertTrue(vanillaDir.isDirectory)

            // Thư mục rỗng xoá thành công với 0 byte giải phóng (không phải null).
            val freedEmpty = AppFileManager.deleteInstalledVersionDir(
                versionsDir, "stale-incomplete", emptySet()
            )
            assertTrue(freedEmpty == 0L)
            assertFalse(File(versionsDir, "stale-incomplete").exists())

            // Sau khi xoá, danh sách chỉ còn các thư mục chưa đụng tới.
            assertEquals(
                listOf(
                    "1.19.4", "1.20.1", "fabric-loader-0.16.14-1.21.4", "forge-47.2.0",
                    "my-custom", "quilt-loader-0.27.1-1.21.3"
                ),
                AppFileManager.listInstalledVersions(versionsDir).map { it.versionId }
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun profileExportJsonRoundTripsAndRejectsForeignFormats() {
        val profile = PlayerProfile(
            "Chia Sẻ Với Bạn", "1.21.4", "fabric", 3.5f, "Vulkan (Zink)", "ellen",
            loaderVersion = "0.16.14",
            jvmArgs = "-Dfile.encoding=UTF-8 -XX:+UseG1GC",
            serverAddress = "play.example.net:25565"
        )
        val encoded = encodeProfileExportJson(profile)
        assertTrue(encoded.contains("\"format\":\"ellen-profile\""))
        assertTrue(encoded.contains("\"version\":1"))
        assertTrue(encoded.contains("\"loaderVersion\":\"0.16.14\""))
        assertTrue(encoded.contains("\"jvmArgs\":\"-Dfile.encoding=UTF-8 -XX:+UseG1GC\""))
        assertTrue(encoded.contains("\"serverAddress\":\"play.example.net:25565\""))
        assertEquals(profile, decodeProfileExportJson(encoded))

        // Định dạng lạ / phiên bản lạ / rác đều -> null (bên nhập từ chối cả gói).
        assertEquals(null, decodeProfileExportJson(null))
        assertEquals(null, decodeProfileExportJson("  "))
        assertEquals(null, decodeProfileExportJson("không phải json"))
        assertEquals(
            null,
            decodeProfileExportJson(
                encoded.replace("\"ellen-profile\"", "\"foreign\"")
            )
        )
        assertEquals(
            null,
            decodeProfileExportJson(encoded.replace("\"version\":1", "\"version\":2"))
        )
        assertEquals(null, decodeProfileExportJson(encodeProfileExportJson(profile.copy(name = " "))))
        assertEquals(null, decodeProfileExportJson(encodeProfileExportJson(profile.copy(version = ""))))

        // Hồ sơ khuyết trường trong gói v1 vẫn rơi về mặc định như JSON đã lưu thường.
        val sparse = decodeProfileExportJson(
            """{"format":"ellen-profile","version":1,"profile":{"name":"X"}}"""
        )!!
        assertEquals("X", sparse.name)
        assertEquals("1.21.4", sparse.version)
        assertEquals("", sparse.loaderVersion)
        assertEquals("", sparse.jvmArgs)
        assertEquals("", sparse.serverAddress)
    }

    @Test
    fun installedVersionsRenameAndCopyWithGuards() {
        val root = Files.createTempDirectory("ellen-rename-copy").toFile()
        try {
            val versionsDir = File(root, "versions").apply { mkdirs() }
            val jarText = "jar-1.20.1-content"
            val jsonText = "{\"id\":\"1.20.1\"}"
            val otherText = "giữ nguyên khi đổi tên"
            val srcDir = File(versionsDir, "1.20.1").apply { mkdirs() }
            File(srcDir, "1.20.1.jar").writeText(jarText)
            File(srcDir, "1.20.1.json").writeText(jsonText)
            File(srcDir, "other.txt").writeText(otherText)
            File(srcDir, "download.jar.part").writeBytes(ByteArray(7))
            File(File(srcDir, "natives").apply { mkdirs() }, "x.bin").writeBytes(ByteArray(3))
            File(versionsDir, "1.19.4").apply { mkdirs() }

            // Chặn tên xấu / trùng nhau / đích đã tồn tại / bản đang dùng: nguồn nguyên vẹn.
            for (bad in listOf("", "  ", ".", "..", "a..b", "a/b", "a\\b", "1.20.1", "1.19.4", "a\tb")) {
                assertFalse(
                    "rename sang tên xấu phải bị chặn: [$bad]",
                    AppFileManager.renameInstalledVersion(versionsDir, "1.20.1", bad, emptySet())
                )
            }
            assertFalse(
                AppFileManager.renameInstalledVersion(
                    versionsDir, "1.20.1", "1.20.1-custom", setOf("1.20.1")
                )
            )
            assertFalse(
                AppFileManager.renameInstalledVersion(versionsDir, "không-có", "x", emptySet())
            )
            assertFalse(
                AppFileManager.renameInstalledVersion(versionsDir, "../outside", "x", emptySet())
            )
            assertTrue(srcDir.isDirectory)
            assertEquals(jarText, File(srcDir, "1.20.1.jar").readText())
            assertTrue(File(versionsDir, "1.19.4").isDirectory)
            assertFalse(File(versionsDir, "1.20.1-custom").exists())

            // Đổi tên thành công: thư mục + <id>.jar/<id>.json đi theo, file còn lại giữ nguyên.
            assertTrue(
                AppFileManager.renameInstalledVersion(
                    versionsDir, "1.20.1", "1.20.1-custom", setOf("1.19.4")
                )
            )
            val renamedDir = File(versionsDir, "1.20.1-custom")
            assertFalse(srcDir.exists())
            assertTrue(renamedDir.isDirectory)
            assertEquals(jarText, File(renamedDir, "1.20.1-custom.jar").readText())
            assertEquals(jsonText, File(renamedDir, "1.20.1-custom.json").readText())
            assertEquals(otherText, File(renamedDir, "other.txt").readText())
            assertEquals(3, File(renamedDir, "natives/x.bin").length())
            assertTrue(File(renamedDir, "download.jar.part").isFile)
            assertFalse(File(renamedDir, "1.20.1.jar").exists())

            // Nhân bản: chặn đích tồn tại / nguồn=đích / tên xấu / nguồn thiếu.
            val expectedCopied =
                jarText.toByteArray(Charsets.UTF_8).size.toLong() +
                    jsonText.toByteArray(Charsets.UTF_8).size +
                    otherText.toByteArray(Charsets.UTF_8).size + 3L
            assertEquals(
                -1L,
                AppFileManager.copyInstalledVersion(versionsDir, "1.20.1-custom", "1.19.4")
            )
            assertEquals(
                -1L,
                AppFileManager.copyInstalledVersion(versionsDir, "1.20.1-custom", "1.20.1-custom")
            )
            assertEquals(
                -1L,
                AppFileManager.copyInstalledVersion(versionsDir, "1.20.1-custom", "a/b")
            )
            assertEquals(
                -1L,
                AppFileManager.copyInstalledVersion(versionsDir, "không-có", "bản-copy")
            )

            val copied = AppFileManager.copyInstalledVersion(
                versionsDir, "1.20.1-custom", "1.20.1-custom-copy"
            )
            assertEquals(expectedCopied, copied)
            val copyDir = File(versionsDir, "1.20.1-custom-copy")
            assertEquals(jarText, File(copyDir, "1.20.1-custom-copy.jar").readText())
            assertEquals(jsonText, File(copyDir, "1.20.1-custom-copy.json").readText())
            assertEquals(otherText, File(copyDir, "other.txt").readText())
            assertEquals(3, File(copyDir, "natives/x.bin").length())
            assertFalse(File(copyDir, "download.jar.part").exists())
            assertFalse(File(copyDir, "1.20.1-custom.jar").exists())
            // Nguồn vẫn nguyên sau khi nhân bản.
            assertEquals(jarText, File(renamedDir, "1.20.1-custom.jar").readText())
            assertTrue(File(renamedDir, "download.jar.part").isFile)

            // Thư mục rỗng nhân bản thành công với 0 byte (khác -1 = bị chặn).
            File(versionsDir, "empty-ver").apply { mkdirs() }
            assertEquals(0L, AppFileManager.copyInstalledVersion(versionsDir, "empty-ver", "empty-copy"))
            assertTrue(File(versionsDir, "empty-copy").isDirectory)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun profileZipRoundTripsAndRejectsSlipAndOverwrite() {
        val root = Files.createTempDirectory("ellen-profile-zip").toFile()
        try {
            fun zipBytesOf(entries: List<Pair<String, ByteArray>>): ByteArray {
                val baos = ByteArrayOutputStream()
                ZipOutputStream(baos).use { zip ->
                    for ((name, data) in entries) {
                        zip.putNextEntry(ZipEntry(name))
                        zip.write(data)
                        zip.closeEntry()
                    }
                }
                return baos.toByteArray()
            }

            val profile = PlayerProfile(
                "Sinh Tồn Bạn Bè", "1.21.4", "fabric", 3.5f, "OpenGL ES", "ellen",
                loaderVersion = "0.16.14",
                jvmArgs = "-Dfile.encoding=UTF-8",
                serverAddress = "play.example.net:25565"
            )
            val sourceVersions = File(root, "source/versions").apply { mkdirs() }
            val sourceVersionDir = File(sourceVersions, "1.21.4").apply { mkdirs() }
            val jarBytes = ByteArray(64) { it.toByte() }
            val jsonBytes = "{\"id\":\"1.21.4\"}".toByteArray(Charsets.UTF_8)
            File(sourceVersionDir, "1.21.4.jar").writeBytes(jarBytes)
            File(sourceVersionDir, "1.21.4.json").writeBytes(jsonBytes)
            File(File(sourceVersionDir, "natives").apply { mkdirs() }, "x.bin")
                .writeBytes(ByteArray(5))

            val exported = ByteArrayOutputStream()
            val written = AppFileManager.exportProfileZip(profile, sourceVersions, exported)
            assertEquals(exported.size().toLong(), written)
            assertTrue(written > 0L)
            val zipBytes = exported.toByteArray()

            // Gói xuất đúng định dạng: profile.json + README.txt + version/<id>/..., không có mods/.
            val entryNames = mutableListOf<String>()
            var decodedInsideZip: PlayerProfile? = null
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    entryNames.add(entry.name)
                    if (entry.name == "profile.json") {
                        decodedInsideZip = decodeProfileExportJson(zip.readBytes().decodeToString())
                    }
                    entry = zip.nextEntry
                }
            }
            assertEquals(
                listOf(
                    "profile.json",
                    "README.txt",
                    "version/",
                    "version/1.21.4/1.21.4.jar",
                    "version/1.21.4/1.21.4.json",
                    "version/1.21.4/natives/",
                    "version/1.21.4/natives/x.bin"
                ),
                entryNames
            )
            assertEquals(profile, decodedInsideZip)

            // Nhập vào versionsDir mới: đúng hồ sơ + đúng thư mục phiên bản, không sót thư mục tạm.
            val targetVersions = File(root, "target/versions")
            val imported = AppFileManager.importProfileZip(
                ByteArrayInputStream(zipBytes), targetVersions
            )
            assertEquals(profile, imported)
            val targetDir = File(targetVersions, "1.21.4")
            assertTrue(targetDir.isDirectory)
            assertTrue(jarBytes.contentEquals(File(targetDir, "1.21.4.jar").readBytes()))
            assertTrue(jsonBytes.contentEquals(File(targetDir, "1.21.4.json").readBytes()))
            assertEquals(5, File(targetDir, "natives/x.bin").length())
            assertEquals(listOf("1.21.4"), targetVersions.listFiles()?.map { it.name }?.sorted().orEmpty())

            // Nhập lại cùng zip: đích đã tồn tại -> từ chối, bản cũ nguyên vẹn.
            assertEquals(
                null,
                AppFileManager.importProfileZip(ByteArrayInputStream(zipBytes), targetVersions)
            )
            assertTrue(jarBytes.contentEquals(File(targetDir, "1.21.4.jar").readBytes()))
            assertEquals(listOf("1.21.4"), targetVersions.listFiles()?.map { it.name }?.sorted().orEmpty())

            // Zip chỉ có profile.json (hồ sơ chưa có thư mục phiên bản lúc xuất) vẫn nhập được
            // dù máy đích đã có sẵn thư mục phiên bản đó — không đụng gì vào bản sẵn có.
            val emptySource = File(root, "empty-source/versions").apply { mkdirs() }
            val profileOnlyOut = ByteArrayOutputStream()
            AppFileManager.exportProfileZip(profile, emptySource, profileOnlyOut)
            assertEquals(
                profile,
                AppFileManager.importProfileZip(
                    ByteArrayInputStream(profileOnlyOut.toByteArray()), targetVersions
                )
            )
            assertTrue(jarBytes.contentEquals(File(targetDir, "1.21.4.jar").readBytes()))

            // Chặn zip-slip: entry ../evil, entry tuyệt đối và entry lạ mods/ đều từ chối cả gói,
            // không sinh file ngoài thư mục đích, không sót thư mục tạm.
            val validProfileEntry = "profile.json" to
                encodeProfileExportJson(profile.copy(version = "1.19.4")).toByteArray(Charsets.UTF_8)
            val slipVersions = File(root, "slip/versions").apply { mkdirs() }
            val slipZip = zipBytesOf(
                listOf(validProfileEntry, "../evil.txt" to ByteArray(4))
            )
            assertEquals(null, AppFileManager.importProfileZip(ByteArrayInputStream(slipZip), slipVersions))
            assertFalse(File(root, "slip/evil.txt").exists())
            assertFalse(File(slipVersions, "evil.txt").exists())
            assertTrue(slipVersions.listFiles().isNullOrEmpty())

            val absoluteZip = zipBytesOf(
                listOf(validProfileEntry, "/evil.txt" to ByteArray(4))
            )
            assertEquals(
                null,
                AppFileManager.importProfileZip(ByteArrayInputStream(absoluteZip), slipVersions)
            )
            assertFalse(File(slipVersions, "evil.txt").exists())

            val foreignZip = zipBytesOf(
                listOf(validProfileEntry, "mods/evil.jar" to ByteArray(4))
            )
            assertEquals(
                null,
                AppFileManager.importProfileZip(ByteArrayInputStream(foreignZip), slipVersions)
            )
            assertFalse(File(slipVersions, "mods").exists())
            assertTrue(slipVersions.listFiles().isNullOrEmpty())

            // Hồ sơ trong zip có version kiểu ../ cũng bị từ chối, không tạo thư mục ngoài.
            val traversalProfile = profile.copy(name = "Xấu", version = "../outside")
            val traversalZip = zipBytesOf(
                listOf(
                    "profile.json" to encodeProfileExportJson(traversalProfile)
                        .toByteArray(Charsets.UTF_8)
                )
            )
            assertEquals(
                null,
                AppFileManager.importProfileZip(ByteArrayInputStream(traversalZip), slipVersions)
            )
            assertFalse(File(root, "slip/outside").exists())
            assertTrue(slipVersions.listFiles().isNullOrEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun installedVersionsAcrossGameHomesListDeleteRenameCopyOnlyInTargetInstance() {
        val root = Files.createTempDirectory("ellen-phase15-gamehomes").toFile()
        try {
            // filesDir giả lập: versions/ gốc + hai instance cách ly + hai nguồn trống/thiếu.
            val filesDir = File(root, "files")
            val rootVersions = File(filesDir, "versions").apply { mkdirs() }
            val instAHome = File(File(filesDir, "instances"), "inst-a")
            val instBHome = File(File(filesDir, "instances"), "inst-b")
            val instAVersions = File(instAHome, "versions").apply { mkdirs() }
            val instBVersions = File(instBHome, "versions").apply { mkdirs() }
            val missingHome = File(File(filesDir, "instances"), "missing")
            val noVersionsHome = File(File(filesDir, "instances"), "no-versions").apply { mkdirs() }

            fun writeVersion(versionsDir: File, id: String, jarText: String, jsonText: String = "{}"): File {
                val dir = File(versionsDir, id).apply { mkdirs() }
                File(dir, "$id.jar").writeText(jarText)
                File(dir, "$id.json").writeText(jsonText)
                return dir
            }

            writeVersion(rootVersions, "1.20.1", "root-1.20.1-jar", "{\"id\":\"root\"}")
            writeVersion(rootVersions, "1.21.4", "root-1.21.4-jar")
            writeVersion(instAVersions, "1.20.1", "inst-a-1.20.1-jar")
            val fabricDir = writeVersion(
                instAVersions, "fabric-loader-0.16.14-1.21.4", "unused", "{\"id\":\"fabric\"}"
            )
            File(fabricDir, "fabric-loader-0.16.14-1.21.4.jar").delete()
            writeVersion(instBVersions, "1.20.1", "inst-b-1.20.1-jar")
            val b194Dir = writeVersion(instBVersions, "1.19.4", "inst-b-1.19.4-jar")
            File(b194Dir, "other.txt").writeText("giữ khi đổi tên")

            // Liệt kê đa gameHome: đủ ba nguồn kèm đúng gameHome/nhãn; nguồn
            // trùng (gốc và inst-a truyền hai lần) chỉ liệt kê một lần;
            // thư mục thiếu/không có versions/ bỏ qua êm.
            val labelsByCanonicalHome = mapOf(
                instAHome.canonicalPath to "Hồ sơ A",
                instBHome.canonicalPath to "Hồ sơ B"
            )
            val items = AppFileManager.listInstalledVersionsInGameHomes(
                gameHomes = listOf(filesDir, instAHome, instBHome, missingHome, noVersionsHome, filesDir, instAHome),
                instanceNameForGameHome = { gameHome -> labelsByCanonicalHome[gameHome.canonicalPath] }
            )
            assertEquals(6, items.size)
            fun idsIn(home: File): List<String> = items.filter {
                it.gameHome.canonicalPath == home.canonicalPath
            }.map { it.versionId }
            assertEquals(listOf("1.20.1", "1.21.4"), idsIn(filesDir))
            assertEquals(listOf("1.20.1", "fabric-loader-0.16.14-1.21.4"), idsIn(instAHome))
            assertEquals(listOf("1.19.4", "1.20.1"), idsIn(instBHome))
            assertTrue(items.all { it.dir.isDirectory })
            assertTrue(items.all { it.dir.canonicalPath.startsWith(it.versionsDir.canonicalPath) })
            val rootItems = items.filter { it.instanceName == null }
            assertEquals(listOf("1.20.1", "1.21.4"), rootItems.map { it.versionId })
            assertTrue(rootItems.all {
                it.gameHome.canonicalPath == filesDir.canonicalPath && it.sourceLabel == "Thư mục chung"
            })
            val aItems = items.filter { it.instanceName == "Hồ sơ A" }
            assertEquals(2, aItems.size)
            assertTrue(aItems.all {
                it.gameHome.canonicalPath == instAHome.canonicalPath &&
                    it.versionsDir.canonicalPath == instAVersions.canonicalPath &&
                    it.sourceLabel == "Hồ sơ A"
            })
            assertTrue(items.filter { it.instanceName == "Hồ sơ B" }.all {
                it.gameHome.canonicalPath == instBHome.canonicalPath &&
                    it.versionsDir.canonicalPath == instBVersions.canonicalPath
            })

            // Mặc định thuần không cấp nhãn: suy tên thư mục instance, gốc là null.
            assertEquals(null, AppFileManager.defaultInstanceNameForGameHome(filesDir))
            assertEquals("inst-a", AppFileManager.defaultInstanceNameForGameHome(instAHome))
            val defaultLabelled = AppFileManager.listInstalledVersionsInGameHomes(listOf(instAHome))
            assertTrue(defaultLabelled.isNotEmpty() && defaultLabelled.all { it.instanceName == "inst-a" })
            // Hàm một thư mục cũ vẫn gắn gameHome là thư mục cha, nhãn null (tương thích Phase 11).
            val singleDirItems = AppFileManager.listInstalledVersions(rootVersions)
            assertTrue(singleDirItems.all {
                it.gameHome.canonicalPath == filesDir.canonicalPath && it.instanceName == null
            })

            // Xoá: chặn theo inUse RIÊNG của từng gameHome. Bản inst-a đang
            // dùng bị chặn ở inst-a nhưng bản trùng tên ở gốc vẫn xoá được;
            // ngược lại gốc đang dùng bị chặn thì bản ở inst-b vẫn xoá được.
            val inUseA = setOf("1.20.1")
            val inUseRoot = setOf("1.21.4")
            assertEquals(null, AppFileManager.deleteInstalledVersionDir(instAVersions, "1.20.1", inUseA))
            assertTrue(File(instAVersions, "1.20.1").isDirectory)
            val freedRoot = AppFileManager.deleteInstalledVersionDir(rootVersions, "1.20.1", inUseRoot)
            assertTrue(freedRoot != null && freedRoot > 0L)
            assertFalse(File(rootVersions, "1.20.1").exists())
            assertTrue(File(instAVersions, "1.20.1").isDirectory)
            assertTrue(File(instBVersions, "1.20.1").isDirectory)
            assertEquals(
                "inst-a-1.20.1-jar",
                File(instAVersions, "1.20.1/1.20.1.jar").readText()
            )

            writeVersion(rootVersions, "1.20.1", "root-1.20.1-jar", "{\"id\":\"root\"}")
            assertEquals(
                null,
                AppFileManager.deleteInstalledVersionDir(rootVersions, "1.20.1", setOf("1.20.1"))
            )
            assertTrue(File(rootVersions, "1.20.1").isDirectory)
            assertTrue(AppFileManager.deleteInstalledVersionDir(instBVersions, "1.20.1", emptySet()) != null)
            assertFalse(File(instBVersions, "1.20.1").exists())
            assertTrue(File(rootVersions, "1.20.1").isDirectory)
            assertTrue(File(instAVersions, "1.20.1").isDirectory)

            // Đổi tên: bị chặn ở đúng instance đang dùng; thành công chỉ
            // đụng thư mục đích, đích chỉ cần chưa tồn tại trong thư mục
            // đó (tên 1.21.4 đã có ở gốc không chặn đổi tên trong inst-b).
            assertFalse(
                AppFileManager.renameInstalledVersion(instAVersions, "1.20.1", "1.20.1-a", inUseA)
            )
            assertTrue(File(instAVersions, "1.20.1").isDirectory)
            assertTrue(
                AppFileManager.renameInstalledVersion(instBVersions, "1.19.4", "1.19.4-custom", emptySet())
            )
            val renamedBDir = File(instBVersions, "1.19.4-custom")
            assertTrue(renamedBDir.isDirectory)
            assertFalse(File(instBVersions, "1.19.4").exists())
            assertEquals("inst-b-1.19.4-jar", File(renamedBDir, "1.19.4-custom.jar").readText())
            assertEquals("giữ khi đổi tên", File(renamedBDir, "other.txt").readText())
            assertFalse(File(rootVersions, "1.19.4-custom").exists())
            assertFalse(File(instAVersions, "1.19.4-custom").exists())
            assertTrue(File(rootVersions, "1.20.1").isDirectory)
            assertTrue(File(instAVersions, "1.20.1").isDirectory)

            assertTrue(
                AppFileManager.renameInstalledVersion(instBVersions, "1.19.4-custom", "1.21.4", emptySet())
            )
            assertTrue(File(instBVersions, "1.21.4").isDirectory)
            assertEquals("root-1.21.4-jar", File(rootVersions, "1.21.4/1.21.4.jar").readText())

            // Nhân bản: chỉ chép trong thư mục của đúng instance; đích
            // trùng tên ở gốc (1.21.4) không chặn nhân bản trong inst-a.
            val fabricCopy = AppFileManager.copyInstalledVersion(
                instAVersions,
                "fabric-loader-0.16.14-1.21.4",
                "fabric-loader-0.16.14-1.21.4-copy"
            )
            assertTrue(fabricCopy > 0L)
            assertEquals(
                "{\"id\":\"fabric\"}",
                File(instAVersions, "fabric-loader-0.16.14-1.21.4-copy/fabric-loader-0.16.14-1.21.4-copy.json")
                    .readText()
            )
            assertTrue(File(fabricDir, "fabric-loader-0.16.14-1.21.4.json").isFile)
            assertFalse(File(rootVersions, "fabric-loader-0.16.14-1.21.4-copy").exists())
            assertFalse(File(instBVersions, "fabric-loader-0.16.14-1.21.4-copy").exists())

            val copiedA1214 = AppFileManager.copyInstalledVersion(instAVersions, "1.20.1", "1.21.4")
            assertTrue(copiedA1214 > 0L)
            assertEquals(
                "inst-a-1.20.1-jar",
                File(instAVersions, "1.21.4/1.21.4.jar").readText()
            )
            assertEquals("root-1.21.4-jar", File(rootVersions, "1.21.4/1.21.4.jar").readText())
            assertEquals(
                "inst-a-1.20.1-jar",
                File(instAVersions, "1.20.1/1.20.1.jar").readText()
            )

            // Sau mọi thao tác, liệt kê lại thấy đúng trạng thái từng nguồn.
            val finalItems = AppFileManager.listInstalledVersionsInGameHomes(
                gameHomes = listOf(filesDir, instAHome, instBHome),
                instanceNameForGameHome = { gameHome -> labelsByCanonicalHome[gameHome.canonicalPath] }
            )
            fun finalIdsIn(home: File): List<String> = finalItems.filter {
                it.gameHome.canonicalPath == home.canonicalPath
            }.map { it.versionId }
            assertEquals(listOf("1.20.1", "1.21.4"), finalIdsIn(filesDir))
            assertEquals(
                listOf(
                    "1.20.1", "1.21.4",
                    "fabric-loader-0.16.14-1.21.4", "fabric-loader-0.16.14-1.21.4-copy"
                ),
                finalIdsIn(instAHome)
            )
            assertEquals(listOf("1.21.4"), finalIdsIn(instBHome))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun contentTabsMapToFolders() {
        assertEquals("mods", ContentTab.MOD.targetFolder)
        assertEquals("modpacks", ContentTab.MODPACK.targetFolder)
        assertEquals("shaderpacks", ContentTab.SHADER.targetFolder)
        assertEquals("resourcepacks", ContentTab.RESPACK.targetFolder)
        assertEquals("saves", ContentTab.WORLD.targetFolder)
    }
}
