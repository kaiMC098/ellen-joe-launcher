package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.AppFileManager
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.data.InstalledVersionKind
import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.decodeAppSettings
import com.ellenjoe.launcher.data.encodeAppSettings
import com.ellenjoe.launcher.data.decodePlayerProfiles
import com.ellenjoe.launcher.data.encodePlayerProfiles
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.data.formatRamGB
import com.ellenjoe.launcher.data.suggestedJavaRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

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
    fun contentTabsMapToFolders() {
        assertEquals("mods", ContentTab.MOD.targetFolder)
        assertEquals("modpacks", ContentTab.MODPACK.targetFolder)
        assertEquals("shaderpacks", ContentTab.SHADER.targetFolder)
        assertEquals("resourcepacks", ContentTab.RESPACK.targetFolder)
        assertEquals("saves", ContentTab.WORLD.targetFolder)
    }
}
