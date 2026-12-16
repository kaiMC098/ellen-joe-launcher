package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.PlayerProfile as EllenPlayerProfile
import com.ellenjoe.launcher.data.engine.ForgeLikeCandidate
import com.ellenjoe.launcher.data.engine.LaunchRequest
import com.ellenjoe.launcher.data.engine.LaunchResult
import com.ellenjoe.launcher.data.engine.SyncCandidate
import com.ellenjoe.launcher.data.engine.ZalithMappings
import com.movtery.zalithlauncher.game.account.AccountType
import com.movtery.zalithlauncher.game.account.yggdrasil.PlayerProfile
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.UUID

class GameEngineTest {

    @Test
    fun launchRequestKeepsServerAddressOptional() {
        val request = LaunchRequest("P", "1.20.1", "forge", "Java 17", 3f, "Vulkan (Zink)", "play.example.net:25565")
        assertEquals("play.example.net:25565", request.serverAddress)
    }

    @Test
    fun javaRuntimeMapsUiLabelsToInternalNames() {
        assertEquals("Internal-21", ZalithMappings.internalJavaRuntime("Java 21", "1.21.4"))
        assertEquals("Internal-17", ZalithMappings.internalJavaRuntime("Java 17", "1.20.1"))
        assertEquals("Internal-8", ZalithMappings.internalJavaRuntime("Java 8", "1.16.5"))
        // Không có JRE 16 trên Android: 1.17 (cần Java 16) chạy bằng Internal-17.
        assertEquals("Internal-17", ZalithMappings.internalJavaRuntime("Java 16", "1.17.1"))
        // Nhãn lạ: suy theo phiên bản game.
        assertEquals("Internal-21", ZalithMappings.internalJavaRuntime("tự động", "1.21.1"))
        assertEquals("Internal-17", ZalithMappings.internalJavaRuntime("", "1.19.4"))
        assertEquals("Internal-8", ZalithMappings.internalJavaRuntime("không rõ", "1.12.2"))
    }

    @Test
    fun rendererLabelsMapToZalithUuids() {
        assertEquals(ZalithMappings.RENDERER_GL4ES, ZalithMappings.rendererUuid("OpenGL ES"))
        assertEquals(ZalithMappings.RENDERER_KOPPER_ZINK, ZalithMappings.rendererUuid("Vulkan (Zink)"))
        assertEquals(ZalithMappings.RENDERER_VIRGL, ZalithMappings.rendererUuid("VirGL"))
        assertEquals(ZalithMappings.RENDERER_MOBILE_GLUES, ZalithMappings.rendererUuid("ANGLE"))
        assertEquals(ZalithMappings.RENDERER_FREEDRENO, ZalithMappings.rendererUuid("Vulkan Native"))
        assertEquals(ZalithMappings.RENDERER_VIRGL, ZalithMappings.rendererUuid("Phần mềm (CPU)"))
        // Nhãn lạ/trống: mặc định an toàn GL4ES.
        assertEquals(ZalithMappings.RENDERER_GL4ES, ZalithMappings.rendererUuid(""))
        assertEquals(ZalithMappings.RENDERER_GL4ES, ZalithMappings.rendererUuid("renderer lạ"))
    }

    @Test
    fun ramConvertsToMegabytesWithFloor() {
        assertEquals(2048, ZalithMappings.ramAllocationMb(2f))
        assertEquals(3584, ZalithMappings.ramAllocationMb(3.5f))
        assertEquals(256, ZalithMappings.ramAllocationMb(0.1f))
    }

    @Test
    fun accountNameIsSanitizedAndUuidIsStandardOffline() {
        assertEquals("EllenPlayer", ZalithMappings.sanitizeAccountName("  "))
        assertEquals("Ellen2026", ZalithMappings.sanitizeAccountName(" Ellen!! 2026 "))
        assertEquals(16, ZalithMappings.sanitizeAccountName("abcdefghijklmnopqrst").length)

        val expected = UUID.nameUUIDFromBytes("OfflinePlayer:EllenPlayer".toByteArray(Charsets.UTF_8)).toString()
        assertEquals(expected, ZalithMappings.offlineUuid("EllenPlayer"))
        assertEquals(expected, ZalithMappings.offlineUuid("EllenPlayer"))
        assertNotEquals(expected, ZalithMappings.offlineUuid("Steve"))
    }

    @Test
    fun buildPlanFromRequest() {
        val plan = ZalithMappings.buildPlan(
            LaunchRequest(
                profileName = "Hồ sơ Ellen",
                version = "1.21.4",
                loader = "Fabric",
                javaRuntime = "Java 21",
                ramGB = 2f,
                renderer = "OpenGL ES",
                serverAddress = "play.example.net:25565",
                offlineName = "EllenPlayer",
                loaderVersion = " 0.16.14 "
            )
        )
        assertEquals("1.21.4", plan.version)
        assertEquals("fabric", plan.loader)
        assertEquals("Internal-21", plan.internalJavaRuntime)
        assertEquals(ZalithMappings.RENDERER_GL4ES, plan.rendererUuid)
        assertEquals(2048, plan.ramMb)
        assertEquals("EllenPlayer", plan.accountName)
        assertEquals(
            UUID.nameUUIDFromBytes("OfflinePlayer:EllenPlayer".toByteArray(Charsets.UTF_8)).toString(),
            plan.accountUuid
        )
        assertEquals("play.example.net:25565", plan.serverAddress)
        assertEquals("0.16.14", plan.loaderVersion)
    }

    @Test
    fun loaderDirectoryNamesFollowZalithConvention() {
        assertEquals(
            "fabric-loader-0.16.14-1.21.4",
            ZalithMappings.loaderVersionDirName("fabric", "0.16.14", "1.21.4")
        )
        assertEquals(
            "quilt-loader-0.27.1-1.21.3",
            ZalithMappings.loaderVersionDirName("Quilt", "0.27.1", "1.21.3")
        )
        // Phase 5: quy ước thật của Zalith cho Forge/NeoForge là
        // forge-<versionName>/neoforge-<versionName> (GameInstaller.createPathConfig),
        // KHÔNG có hậu tố -<mc> như fabric-loader.
        assertEquals(
            "forge-47.2.0",
            ZalithMappings.loaderVersionDirName("forge", "47.2.0", "1.20.1")
        )
        assertEquals(
            "neoforge-21.1.77",
            ZalithMappings.loaderVersionDirName("NeoForge", "21.1.77", "1.21.1")
        )
        // Loader không đi đường này / thiếu số phiên bản: không sinh tên.
        assertEquals(null, ZalithMappings.loaderVersionDirName("vanilla", "0.16.14", "1.21.4"))
        assertEquals(null, ZalithMappings.loaderVersionDirName("forge", " ", "1.20.1"))
        assertEquals(null, ZalithMappings.loaderVersionDirName("fabric", "0.16.14", ""))
        assertEquals(null, ZalithMappings.loaderVersionDirName("neoforge", "21.1.77", ""))
    }

    @Test
    fun forgeLikeDirNameParsesBackVersion() {
        assertEquals("47.2.0", ZalithMappings.forgeLikeDirNameVersion("forge", "forge-47.2.0"))
        assertEquals(
            "21.1.72-beta",
            ZalithMappings.forgeLikeDirNameVersion("neoforge", "neoforge-21.1.72-beta")
        )
        // Sai tiền tố / rỗng sau tiền tố / loader khác: không tách được.
        assertEquals(null, ZalithMappings.forgeLikeDirNameVersion("forge", "neoforge-21.1.77"))
        assertEquals(null, ZalithMappings.forgeLikeDirNameVersion("forge", "forge-"))
        assertEquals(null, ZalithMappings.forgeLikeDirNameVersion("forge", "1.20.1"))
        assertEquals(
            null,
            ZalithMappings.forgeLikeDirNameVersion("fabric", "fabric-loader-0.16.14-1.21.4")
        )
    }

    @Test
    fun forgeInstallerPickPrefersRecommendedInstallerAndSkipsNulls() {
        // Ưu tiên installer jar được đánh dấu recommended; mục null/trống bị bỏ qua.
        assertEquals(
            "54.0.1",
            ZalithMappings.pickLatestForgeInstallerVersion(
                listOf(
                    ForgeLikeCandidate("54.0.26", category = "installer"),
                    ForgeLikeCandidate("54.0.1", category = "installer", recommended = true),
                    null,
                    ForgeLikeCandidate(null, category = "installer"),
                    ForgeLikeCandidate(" ", category = "installer"),
                    ForgeLikeCandidate("53.0.0", category = "universal", recommended = true)
                )
            )
        )
        // Không có recommended: lấy installer đầu tiên (mới nhất theo thứ tự API).
        assertEquals(
            "47.3.0",
            ZalithMappings.pickLatestForgeInstallerVersion(
                listOf(
                    ForgeLikeCandidate("47.3.0", category = "installer"),
                    ForgeLikeCandidate("47.2.0", category = "installer", recommended = true)
                        .copy(recommended = false),
                    ForgeLikeCandidate("47.1.0", category = "universal")
                )
            )
        )
        // Không có installer nào: recommended bất kỳ, rồi bản đầu tiên.
        assertEquals(
            "14.23.5.2860",
            ZalithMappings.pickLatestForgeInstallerVersion(
                listOf(
                    ForgeLikeCandidate("14.23.5.2861", category = "universal"),
                    ForgeLikeCandidate("14.23.5.2860", category = "client", recommended = true)
                )
            )
        )
        assertEquals(
            "14.23.5.2861",
            ZalithMappings.pickLatestForgeInstallerVersion(
                listOf(ForgeLikeCandidate("14.23.5.2861", category = "universal"))
            )
        )
        // Danh sách rỗng / toàn mục hỏng: null để rơi xuống bản đã cài.
        assertEquals(null, ZalithMappings.pickLatestForgeInstallerVersion(emptyList()))
        assertEquals(
            null,
            ZalithMappings.pickLatestForgeInstallerVersion(
                listOf(null, ForgeLikeCandidate(null), ForgeLikeCandidate(""))
            )
        )
    }

    @Test
    fun neoForgeInstallerPickSkipsBetaAndNulls() {
        // Bỏ qua beta (cờ lẫn tên chứa "beta") và mục null khi còn bản thường.
        assertEquals(
            "21.1.72",
            ZalithMappings.pickLatestNeoForgeInstallerVersion(
                listOf(
                    null,
                    ForgeLikeCandidate("21.1.77-beta", beta = true),
                    ForgeLikeCandidate("21.1.75", beta = false)
                        .copy(versionName = "21.1.75-beta"),
                    ForgeLikeCandidate("21.1.72"),
                    ForgeLikeCandidate("21.1.66")
                )
            )
        )
        // Toàn beta: lấy bản đầu tiên hợp lệ (vẫn là mới nhất).
        assertEquals(
            "21.1.77-beta",
            ZalithMappings.pickLatestNeoForgeInstallerVersion(
                listOf(
                    ForgeLikeCandidate(null),
                    ForgeLikeCandidate("21.1.77-beta", beta = true)
                )
            )
        )
        assertEquals(null, ZalithMappings.pickLatestNeoForgeInstallerVersion(emptyList()))
        assertEquals(
            null,
            ZalithMappings.pickLatestNeoForgeInstallerVersion(listOf(null, ForgeLikeCandidate(" ")))
        )
    }

    @Test
    fun forgePinnedAndProcessedInheritFollowGameInstallerLogic() {
        // normalize: versionName dạng <mc>-<build> tách inherit từ versionName.
        assertEquals(
            "41.2.8" to "1.19.3",
            ZalithMappings.normalizeForgePinnedVersion("1.19.3", "1.19.3-41.2.8")
        )
        assertEquals(
            "47.2.0" to "1.20.1",
            ZalithMappings.normalizeForgePinnedVersion("1.20.1", "47.2.0")
        )
        // processedInherit: chỉ Forge (không NeoForge) tách từ versionName.
        assertEquals(
            "1.19.3",
            ZalithMappings.processedForgeInherit(false, "1.19.3", "1.19.3-41.2.8")
        )
        assertEquals(
            "1.20.1",
            ZalithMappings.processedForgeInherit(false, "1.20.1", "47.2.0")
        )
        assertEquals(
            "1.20.1",
            ZalithMappings.processedForgeInherit(true, "1.20.1", "47.1.99")
        )
    }

    @Test
    fun neoForgeRawVersionRebuildsLegacy1201Form() {
        // Hiện đại: versionName chính là rawVersion để ghép URL installer.
        assertEquals(
            "21.1.77" to false,
            ZalithMappings.neoForgeRawVersion("1.21.1", "21.1.77")
        )
        assertEquals(
            "21.1.72-beta" to false,
            ZalithMappings.neoForgeRawVersion("1.21.1", "21.1.72-beta")
        )
        // Legacy 1.20.1: versionName đã bị rút còn 47.1.99, raw phải ghép lại.
        assertEquals(
            "1.20.1-47.1.99" to true,
            ZalithMappings.neoForgeRawVersion("1.20.1", "47.1.99")
        )
        assertEquals(
            "1.20.1-47.1.99" to true,
            ZalithMappings.neoForgeRawVersion("1.20.1", "1.20.1-47.1.99")
        )
    }

    @Test
    fun mergedForgeLikeVersionNeedsIdLaunchForAndLoaderLibrary() {
        val forgeLibs = listOf(
            "net.minecraftforge:forge:1.20.1-47.2.0",
            "org.lwjgl:lwjgl:3.3.3"
        )
        // Bản đã merge xong của Zalith: id khớp thư mục, hết inheritsFrom,
        // LaunchFor ghi Minecraft 1.20.1, có thư viện forge chính.
        assertTrue(
            ZalithMappings.isMergedForgeLikeVersion(
                loader = "forge", mcVersion = "1.20.1", expectedId = "forge-47.2.0",
                jsonId = "forge-47.2.0", inheritsFrom = null,
                launchForMinecraftVersion = "1.20.1", libraryNames = forgeLibs
            )
        )
        assertTrue(
            ZalithMappings.isMergedForgeLikeVersion(
                loader = "neoforge", mcVersion = "1.20.1", expectedId = "neoforge-47.1.99",
                jsonId = "neoforge-47.1.99", inheritsFrom = "",
                launchForMinecraftVersion = "1.20.1",
                libraryNames = listOf("net.neoforged.fancymodloader:loader:1.20.1-47.1.99")
            )
        )
        // JSON installer chưa merge (còn inheritsFrom) -> chưa dùng lại được.
        assertTrue(
            !ZalithMappings.isMergedForgeLikeVersion(
                loader = "forge", mcVersion = "1.20.1", expectedId = "forge-47.2.0",
                jsonId = "forge-47.2.0", inheritsFrom = "1.20.1",
                launchForMinecraftVersion = "1.20.1", libraryNames = forgeLibs
            )
        )
        // Thiếu LaunchFor / sai bản MC / sai id / thiếu thư viện loader -> false.
        assertTrue(
            !ZalithMappings.isMergedForgeLikeVersion(
                loader = "forge", mcVersion = "1.20.1", expectedId = "forge-47.2.0",
                jsonId = "forge-47.2.0", inheritsFrom = null,
                launchForMinecraftVersion = null, libraryNames = forgeLibs
            )
        )
        assertTrue(
            !ZalithMappings.isMergedForgeLikeVersion(
                loader = "forge", mcVersion = "1.20.1", expectedId = "forge-47.2.0",
                jsonId = "forge-47.2.0", inheritsFrom = null,
                launchForMinecraftVersion = "1.21.1", libraryNames = forgeLibs
            )
        )
        assertTrue(
            !ZalithMappings.isMergedForgeLikeVersion(
                loader = "forge", mcVersion = "1.20.1", expectedId = "forge-47.2.0",
                jsonId = "1.20.1", inheritsFrom = null,
                launchForMinecraftVersion = "1.20.1", libraryNames = forgeLibs
            )
        )
        assertTrue(
            !ZalithMappings.isMergedForgeLikeVersion(
                loader = "neoforge", mcVersion = "1.21.1", expectedId = "neoforge-21.1.77",
                jsonId = "neoforge-21.1.77", inheritsFrom = null,
                launchForMinecraftVersion = "1.21.1",
                libraryNames = listOf("org.lwjgl:lwjgl:3.3.3")
            )
        )
    }

    @Test
    fun latestLoaderPickPrefersStableFabricAndNonBetaQuilt() {
        // Fabric: bản ổn định đầu tiên trong danh sách API.
        assertEquals(
            "0.16.14",
            ZalithMappings.pickLatestFabricVersion(
                listOf("0.17.0" to false, "0.16.14" to true, "0.16.9" to true)
            )
        )
        // Fabric: không có bản ổn định nào thì lấy bản đầu tiên; danh sách rỗng -> null.
        assertEquals("0.17.0", ZalithMappings.pickLatestFabricVersion(listOf("0.17.0" to false)))
        assertEquals(null, ZalithMappings.pickLatestFabricVersion(emptyList()))

        // Quilt: bỏ qua bản beta đứng trước (không tin cờ stable ngược của lớp chép).
        assertEquals(
            "0.27.1",
            ZalithMappings.pickLatestQuiltVersion(listOf("0.28.0-beta.1", "0.27.1", "0.27.0"))
        )
        assertEquals("0.28.0-beta.1", ZalithMappings.pickLatestQuiltVersion(listOf("0.28.0-beta.1")))
        assertEquals(null, ZalithMappings.pickLatestQuiltVersion(emptyList()))
    }

    @Test
    fun syncPlanCopiesOnlyMissingOrDifferentSizedFiles() {
        val root = Files.createTempDirectory("ellen-sync-pure").toFile()
        try {
            fun candidate(name: String, sourceSize: Long, targetSize: Long?) =
                SyncCandidate(
                    source = File(root, name),
                    target = File(root, "instance/$name"),
                    sourceSize = sourceSize,
                    targetSize = targetSize
                )

            val plan = ZalithMappings.planContentCopies(
                listOf(
                    candidate("missing.jar", 10, null), // đích chưa có -> chép
                    candidate("same.jar", 10, 10), // giống hệt -> không chép đè
                    candidate("changed.jar", 10, 4), // khác kích thước -> chép
                    candidate("growing.jar.part", 10, null) // đang tải dở -> bỏ qua
                )
            )
            assertEquals(
                setOf("missing.jar", "changed.jar"),
                plan.map { it.source.name }.toSet()
            )

            // Nguồn trùng đích (instance chính là filesDir như hiện nay): không bao giờ chép lên chính nó.
            val same = File(root, "mods/a.jar")
            val identityPlan = ZalithMappings.planContentCopies(
                listOf(SyncCandidate(same, same, 5, 999))
            )
            assertTrue(identityPlan.isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun instanceSyncGatheringUsesModsJarsAndPackFiles() {
        val root = Files.createTempDirectory("ellen-sync-instance").toFile()
        try {
            val sourceRoot = File(root, "files").apply { mkdirs() }
            val instanceDir = File(root, "instance").apply { mkdirs() }

            fun write(dir: File, name: String, bytes: Int): File {
                dir.mkdirs()
                return File(dir, name).apply { writeBytes(ByteArray(bytes)) }
            }

            write(File(sourceRoot, "mods"), "a.jar", 3)
            write(File(sourceRoot, "mods"), "b.jar", 5)
            write(File(sourceRoot, "mods"), "note.txt", 4) // không phải jar -> bỏ qua
            write(File(sourceRoot, "mods"), "dl.jar.part", 9) // tải dở -> bỏ qua

            write(File(sourceRoot, "resourcepacks"), "pack.zip", 4) // chưa có ở instance -> chép
            write(File(sourceRoot, "resourcepacks"), "same.zip", 6)
            write(File(instanceDir, "resourcepacks"), "same.zip", 6) // cùng kích thước -> bỏ qua

            write(File(sourceRoot, "shaderpacks"), "s.zip", 7)
            write(File(instanceDir, "shaderpacks"), "s.zip", 99) // khác kích thước -> chép
            write(File(sourceRoot, "shaderpacks"), "old.zip", 2)
            write(File(instanceDir, "shaderpacks"), "old.zip", 2) // cùng kích thước -> bỏ qua

            val plan = ZalithMappings.planInstanceContentSync(sourceRoot, instanceDir)
            assertEquals(
                setOf("a.jar", "b.jar", "pack.zip", "s.zip"),
                plan.map { it.target.name }.toSet()
            )
            assertTrue(
                plan.all { it.target.path.startsWith(File(instanceDir, "mods").path) ||
                    it.target.path.startsWith(File(instanceDir, "resourcepacks").path) ||
                    it.target.path.startsWith(File(instanceDir, "shaderpacks").path) }
            )

            // Thư mục instance trùng cây nguồn (bố cục filesDir hiện tại): không có gì để chép.
            assertTrue(ZalithMappings.planInstanceContentSync(sourceRoot, sourceRoot).isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun microsoftAccountFromSampleMinecraftProfile() {
        // Response hồ sơ Minecraft mẫu đúng dạng api.minecraftservices.com/profile.
        val profileJson = """{"id":"069a79f444e94726a5befca90e38aaf5","name":"EllenPlayer",""" +
            """"skins":[{"id":"skin1","state":"ACTIVE","url":"https://example.invalid/skin.png",""" +
            """"textureKey":"key1","variant":"CLASSIC"}],"capes":[]}"""
        val profile = Json { ignoreUnknownKeys = true }
            .decodeFromString<PlayerProfile>(profileJson)
        val now = 1_700_000_000_000L
        val stored = ZalithMappings.microsoftAccountFromAuth(
            username = profile.name,
            profileId = profile.id,
            accessToken = "sample-access-token",
            expiresInSeconds = 86_400,
            nowMillis = now,
            refreshToken = "sample-refresh-token",
            xUid = "xuid-sample",
            clientToken = "client-sample",
            uniqueUUID = "unique-1"
        )
        assertEquals("EllenPlayer", stored.username)
        assertEquals("069a79f444e94726a5befca90e38aaf5", stored.profileId)
        assertEquals(now + 86_400_000L, stored.expiresAt)
        assertEquals("sample-refresh-token", stored.refreshToken)
        assertEquals("unique-1", stored.uniqueUUID)
        // toString phục vụ log/debug không được lộ access/refresh token.
        assertTrue(!stored.toString().contains("sample-access-token"))
        assertTrue(!stored.toString().contains("sample-refresh-token"))
        // Còn hạn + đúng chế độ Microsoft -> dùng thẳng để chơi online.
        assertEquals(stored, ZalithMappings.usableMicrosoftAccount("Microsoft", stored, now))
    }

    @Test
    fun usableMicrosoftAccountRejectsExpiredBlankAndWrongMode() {
        val now = 1_700_000_000_000L
        val base = ZalithMappings.StoredMicrosoftAccount(
            uniqueUUID = "unique-1",
            username = "EllenPlayer",
            profileId = "069a79f444e94726a5befca90e38aaf5",
            accessToken = "real-looking-access-token",
            expiresAt = now + 3_600_000L,
            clientToken = "client-sample",
            refreshToken = "refresh-sample",
            xUid = "xuid-sample"
        )
        assertEquals(base, ZalithMappings.usableMicrosoftAccount("Microsoft", base, now))
        // Sát hạn (trong biên an toàn 60 giây) / hết hạn / không có hạn -> không dùng thẳng.
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Microsoft", base.copy(expiresAt = now + 30_000L), now))
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Microsoft", base.copy(expiresAt = now - 1L), now))
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Microsoft", base.copy(expiresAt = 0L), now))
        // Token rỗng/giả kiểu LOCAL.
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Microsoft", base.copy(accessToken = "0"), now))
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Microsoft", base.copy(accessToken = "  "), now))
        // profileId/tên sai định dạng Minecraft.
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Microsoft", base.copy(profileId = "not-a-uuid"), now))
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Microsoft", base.copy(username = "tên xấu!"), now))
        // Sai chế độ / chưa có hồ sơ.
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Offline", base, now))
        assertEquals(null, ZalithMappings.usableMicrosoftAccount("Microsoft", null, now))
        // Chuỗi chế độ cũ thời đăng nhập web vẫn được nhận diện là Microsoft.
        assertTrue(ZalithMappings.isMicrosoftAccountMode("Microsoft (đang đăng nhập web)"))
        assertTrue(ZalithMappings.isMicrosoftAccountMode("Microsoft"))
        assertTrue(!ZalithMappings.isMicrosoftAccountMode("Offline"))
        assertEquals(
            base,
            ZalithMappings.usableMicrosoftAccount("Microsoft (đang đăng nhập web)", base, now)
        )
    }

    @Test
    fun resolveLaunchAccountUsesMicrosoftWhenUsableElseOffline() {
        val now = 1_700_000_000_000L
        val stored = ZalithMappings.StoredMicrosoftAccount(
            uniqueUUID = "unique-1",
            username = "EllenPlayer",
            profileId = "069a79f444e94726a5befca90e38aaf5",
            accessToken = "real-looking-access-token",
            expiresAt = now + 3_600_000L,
            clientToken = "client-sample",
            refreshToken = "refresh-sample",
            xUid = "xuid-sample"
        )
        val ms = ZalithMappings.resolveLaunchAccount("Microsoft", stored, now, "Steve_2026")
        assertTrue(ms.isMicrosoft)
        assertEquals(AccountType.MICROSOFT.tag, ms.accountTypeTag)
        assertEquals("EllenPlayer", ms.username)
        assertEquals("069a79f444e94726a5befca90e38aaf5", ms.profileId)
        assertEquals("real-looking-access-token", ms.accessToken)
        assertEquals("refresh-sample", ms.refreshToken)
        assertEquals("xuid-sample", ms.xUid)
        assertTrue(!ms.toString().contains("real-looking-access-token"))

        // Chế độ Offline thắng hồ sơ Microsoft đã lưu: LOCAL token "0" + UUID offline chuẩn.
        val local = ZalithMappings.resolveLaunchAccount("Offline", stored, now, "Steve_2026")
        assertTrue(!local.isMicrosoft)
        assertEquals(AccountType.LOCAL.tag, local.accountTypeTag)
        assertEquals("Steve_2026", local.username)
        assertEquals(ZalithMappings.offlineUuid("Steve_2026"), local.profileId)
        assertEquals("0", local.accessToken)
        assertEquals(null, local.xUid)

        // Microsoft nhưng token hết hạn / chưa có hồ sơ -> LOCAL (engine thử refresh trước).
        assertTrue(
            !ZalithMappings.resolveLaunchAccount(
                "Microsoft", stored.copy(expiresAt = now - 1_000L), now, "Steve_2026"
            ).isMicrosoft
        )
        assertTrue(
            !ZalithMappings.resolveLaunchAccount("Microsoft", null, now, "Steve_2026").isMicrosoft
        )
    }

    @Test
    fun pickStoredMicrosoftAccountChoosesLatestExpiry() {
        val older = ZalithMappings.StoredMicrosoftAccount(username = "OldName", expiresAt = 100L)
        val newer = ZalithMappings.StoredMicrosoftAccount(username = "NewName", expiresAt = 200L)
        assertEquals(newer, ZalithMappings.pickStoredMicrosoftAccount(listOf(older, newer)))
        assertEquals(newer, ZalithMappings.pickStoredMicrosoftAccount(listOf(newer, older)))
        assertEquals(null, ZalithMappings.pickStoredMicrosoftAccount(emptyList()))
    }

    @Test
    fun pinnedLoaderVersionWinsElseProfilePinElseLatest() {
        // Request đã ghim: dùng đúng bản đó, thắng bản ghim trong hồ sơ.
        assertEquals(
            "0.16.14",
            ZalithMappings.resolvePinnedLoaderVersion(" 0.16.14 ", "0.15.0", "fabric", "fabric")
        )
        // Request trống: lấy bản ghim của hồ sơ khi loader trùng (không phân biệt hoa/thường).
        assertEquals(
            "47.2.0",
            ZalithMappings.resolvePinnedLoaderVersion("", "47.2.0", "Forge", "forge")
        )
        assertEquals(
            "21.1.77",
            ZalithMappings.resolvePinnedLoaderVersion("  ", "21.1.77", "neoforge", "NeoForge")
        )
        // Loader không trùng / thiếu phía nào: không ghim nhầm -> "" = mới nhất.
        assertEquals(
            "",
            ZalithMappings.resolvePinnedLoaderVersion("", "47.2.0", "fabric", "forge")
        )
        assertEquals(
            "",
            ZalithMappings.resolvePinnedLoaderVersion("", "0.16.14", "", "fabric")
        )
        assertEquals(
            "",
            ZalithMappings.resolvePinnedLoaderVersion("", "0.16.14", "fabric", null)
        )
        // Hồ sơ chưa ghim / chưa có hồ sơ: "" = mới nhất như trước Phase 7.
        assertEquals("", ZalithMappings.resolvePinnedLoaderVersion("", null, "fabric", "fabric"))
        assertEquals("", ZalithMappings.resolvePinnedLoaderVersion("", "  ", "fabric", "fabric"))
        assertEquals("", ZalithMappings.resolvePinnedLoaderVersion("", "", "vanilla", "vanilla"))
    }

    @Test
    fun buildPlanResolvesTouchOverlayControls() {
        // Tầng gọi không truyền gì (null): mặc định khớp AppSettings.
        val defaults = ZalithMappings.buildPlan(
            LaunchRequest("P", "1.21.4", "fabric", "Java 21", 2f, "OpenGL ES")
        )
        assertEquals(58, defaults.ctlSize)
        assertEquals(100, defaults.ctlOpacity)
        assertEquals("left", defaults.joySide)
        assertEquals(true, defaults.showJoystick)
        assertEquals(true, defaults.showCtlButtons)

        // Giá trị truyền rõ ràng thắng; joySide chuẩn hoá về right/left.
        val custom = ZalithMappings.buildPlan(
            LaunchRequest(
                "P", "1.21.4", "fabric", "Java 21", 2f, "OpenGL ES",
                ctlSize = 72, ctlOpacity = 55, joySide = " Right ",
                showJoystick = false, showCtlButtons = false
            )
        )
        assertEquals(72, custom.ctlSize)
        assertEquals(55, custom.ctlOpacity)
        assertEquals("right", custom.joySide)
        assertEquals(false, custom.showJoystick)
        assertEquals(false, custom.showCtlButtons)

        // Ngoài biên an toàn thì kẹp lại; joySide lạ -> left.
        val clamped = ZalithMappings.buildPlan(
            LaunchRequest(
                "P", "1.21.4", "fabric", "Java 21", 2f, "OpenGL ES",
                ctlSize = 5, ctlOpacity = 250, joySide = "ở đâu đó"
            )
        )
        assertEquals(24, clamped.ctlSize)
        assertEquals(100, clamped.ctlOpacity)
        assertEquals("left", clamped.joySide)
    }

    @Test
    fun buildPlanResolvesPhase8OffsetsSensitivityAndPad() {
        // Tầng gọi không truyền gì (null): mặc định khớp AppSettings.
        val defaults = ZalithMappings.buildPlan(
            LaunchRequest("P", "1.21.4", "fabric", "Java 21", 2f, "OpenGL ES")
        )
        assertEquals(0f, defaults.joyOffsetX, 0f)
        assertEquals(0f, defaults.joyOffsetY, 0f)
        assertEquals(0f, defaults.btnOffsetX, 0f)
        assertEquals(0f, defaults.btnOffsetY, 0f)
        assertEquals(5, defaults.touchSensitivity)
        assertEquals(12, defaults.padDeadzone)
        assertEquals(true, defaults.padVibration)

        // Giá trị truyền rõ ràng thắng; offset ngoài -1..1 và NaN bị kẹp/sửa.
        val custom = ZalithMappings.buildPlan(
            LaunchRequest(
                "P", "1.21.4", "fabric", "Java 21", 2f, "OpenGL ES",
                joyOffsetX = 0.5f, joyOffsetY = -2f,
                btnOffsetX = Float.NaN, btnOffsetY = 0.75f,
                touchSensitivity = 99, padDeadzone = 33, padVibration = false
            )
        )
        assertEquals(0.5f, custom.joyOffsetX, 0f)
        assertEquals(-1f, custom.joyOffsetY, 0f)
        assertEquals(0f, custom.btnOffsetX, 0f)
        assertEquals(0.75f, custom.btnOffsetY, 0f)
        assertEquals(10, custom.touchSensitivity)
        assertEquals(33, custom.padDeadzone)
        assertEquals(false, custom.padVibration)
    }

    @Test
    fun ctlOffsetNormalizationClampAndDragStayInsideContainer() {
        // Chuẩn hoá một trục: null/không hữu hạn -> 0, ngoài biên -> kẹp.
        assertEquals(0f, ZalithMappings.normalizeCtlOffset(null), 0f)
        assertEquals(0f, ZalithMappings.normalizeCtlOffset(Float.NaN), 0f)
        assertEquals(0f, ZalithMappings.normalizeCtlOffset(Float.POSITIVE_INFINITY), 0f)
        assertEquals(1f, ZalithMappings.normalizeCtlOffset(2.5f), 0f)
        assertEquals(-1f, ZalithMappings.normalizeCtlOffset(-2.5f), 0f)
        assertEquals(0.25f, ZalithMappings.normalizeCtlOffset(0.25f), 0f)
        assertEquals(5, ZalithMappings.normalizeTouchSensitivity(null))
        assertEquals(1, ZalithMappings.normalizeTouchSensitivity(0))
        assertEquals(10, ZalithMappings.normalizeTouchSensitivity(11))
        assertEquals(12, ZalithMappings.normalizePadDeadzone(null))
        assertEquals(0, ZalithMappings.normalizePadDeadzone(-3))
        assertEquals(90, ZalithMappings.normalizePadDeadzone(200))

        // Khung 1000×600, cụm 100×100 neo góc dưới-trái (defaultLeft=0,
        // defaultTop=500): sang phải/lên còn chỗ, sang trái/xuống bị kẹp 0.
        val rightUp = ZalithMappings.clampCtlOffset(
            1f, -1f, 1000f, 600f, 100f, 100f, 0f, 500f
        )
        assertEquals(1f, rightUp.first, 0f)
        assertEquals(-1f, rightUp.second, 0f)
        val leftDown = ZalithMappings.clampCtlOffset(
            -1f, 1f, 1000f, 600f, 100f, 100f, 0f, 500f
        )
        assertEquals(0f, leftDown.first, 0f)
        assertEquals(0f, leftDown.second, 0f)

        // Neo góc dưới-phải đối xứng: trái/lên hết biên, phải/xuống tự do.
        val rightDownEdge = ZalithMappings.clampCtlOffset(
            1f, 1f, 1000f, 600f, 100f, 100f, 900f, 500f
        )
        assertEquals(0f, rightDownEdge.first, 0f)
        assertEquals(0f, rightDownEdge.second, 0f)

        // Kéo ngón tay: (125px, -75px) trên khung 1000×600 = (+0.25, -0.25);
        // kéo quá mép thì dừng ở biên như clampCtlOffset.
        val dragged = ZalithMappings.draggedCtlOffset(
            0f, 0f, 125f, -75f, 1000f, 600f, 100f, 100f, 0f, 500f
        )
        assertEquals(0.25f, dragged.first, 0.0001f)
        assertEquals(-0.25f, dragged.second, 0.0001f)
        val draggedPastEdge = ZalithMappings.draggedCtlOffset(
            0f, 0f, -10_000f, 10_000f, 1000f, 600f, 100f, 100f, 0f, 500f
        )
        assertEquals(0f, draggedPastEdge.first, 0f)
        assertEquals(0f, draggedPastEdge.second, 0f)

        // Chuẩn hoá -> pixel: offset × nửa khung theo từng trục.
        val px = ZalithMappings.ctlOffsetPx(0.5f, -1f, 1000f, 600f)
        assertEquals(250f, px.first, 0f)
        assertEquals(-300f, px.second, 0f)
    }

    @Test
    fun touchSensitivityDrivesLookFactorAndJoystickThreshold() {
        // Hệ số nhìn-quanh giữ công thức cũ 0.7 + nhạy×0.22.
        assertEquals(1.8f, ZalithMappings.touchLookFactor(null), 0.0001f)
        assertEquals(0.92f, ZalithMappings.touchLookFactor(1), 0.0001f)
        assertEquals(2.9f, ZalithMappings.touchLookFactor(10), 0.0001f)
        // Ngưỡng WASD đối xứng quanh mặc định 5 = 0.35 như trước Phase 8.
        assertEquals(0.35f, ZalithMappings.joystickWasdThreshold(null), 0.0001f)
        assertEquals(0.51f, ZalithMappings.joystickWasdThreshold(1), 0.0001f)
        assertEquals(0.15f, ZalithMappings.joystickWasdThreshold(10), 0.0001f)
    }

    @Test
    fun downloadProgressTextUsesRealTaskDataOnly() {
        // Đủ dữ kiện thật: tiêu đề • thông điệp task • phần trăm • tốc độ.
        val full = ZalithMappings.formatDownloadProgress(
            title = "Kiểm tra/tải file game",
            progress = 0.42f,
            message = "Đang tải 12/30 file",
            speedBytesPerSec = 2L * 1024L * 1024L
        )
        assertTrue(full.contains("Kiểm tra/tải file game"))
        assertTrue(full.contains("Đang tải 12/30 file"))
        assertTrue(full.contains("42%"))
        assertTrue(full.contains("2 MB/s"))

        // Tiến độ không xác định (-1/NaN): không bịa phần trăm.
        val indeterminate = ZalithMappings.formatDownloadProgress("Tải loader", -1f, null, null)
        assertEquals("Tải loader", indeterminate)
        val nan = ZalithMappings.formatDownloadProgress("Tải loader", Float.NaN, "  ", 0L)
        assertEquals("Tải loader", nan)

        // Chỉ có tốc độ (vd tải installer Forge): hiện tốc độ, không phần trăm.
        val speedOnly = ZalithMappings.formatDownloadProgress(
            "Tải installer forge 47.2.0", -1f, null, 512L * 1024L
        )
        assertTrue(speedOnly.contains("512 KB/s"))
        assertTrue(!speedOnly.contains("%"))

        // Hoàn tất -> 100%; thông điệp quá dài bị cắt gọn cho OSD.
        val done = ZalithMappings.formatDownloadProgress("Xong", 1f, "x".repeat(200), null)
        assertTrue(done.contains("100%"))
        assertTrue(done.length < 140)
    }

    @Test
    fun profileJvmArgsAndServerResolveRequestFirstThenProfile() {
        // Request đã đặt thắng hồ sơ; khoảng trắng thừa bị trim.
        assertEquals(
            "-Drequest=1",
            ZalithMappings.resolveProfileJvmArgs("  -Drequest=1 ", "-Dprofile=1")
        )
        assertEquals(
            "play.request.net:25566",
            ZalithMappings.resolveProfileServerAddress(
                " play.request.net:25566 ", "play.profile.net:25565"
            )
        )
        // Request trống/null: lấy của hồ sơ (đường HomeScreen cũ luôn truyền
        // serverAddress = null và jvmArgs rỗng nên hồ sơ Phase 9 có tác dụng).
        assertEquals(
            "-Dprofile=1",
            ZalithMappings.resolveProfileJvmArgs("", " -Dprofile=1 ")
        )
        assertEquals(
            "play.profile.net:25565",
            ZalithMappings.resolveProfileServerAddress(null, " play.profile.net:25565 ")
        )
        assertEquals(
            "play.profile.net",
            ZalithMappings.resolveProfileServerAddress("  ", "play.profile.net")
        )
        // Cả hai trống: không JVM tuỳ chỉnh / vào menu chính như trước.
        assertEquals("", ZalithMappings.resolveProfileJvmArgs("", ""))
        assertEquals("", ZalithMappings.resolveProfileJvmArgs(null, null))
        assertEquals(null, ZalithMappings.resolveProfileServerAddress(null, null))
        assertEquals(null, ZalithMappings.resolveProfileServerAddress("", "  "))
    }

    @Test
    fun buildPlanCarriesPhase9JvmArgsServerAndDriverSettings() {
        // Không truyền gì Phase 9: mặc định đúng shim Zalith (không JVM tuỳ
        // chỉnh, Turnip đóng gói, ba toggle false).
        val defaults = ZalithMappings.buildPlan(
            LaunchRequest("P", "1.21.4", "fabric", "Java 21", 2f, "OpenGL ES")
        )
        assertEquals("", defaults.jvmArgs)
        assertEquals(null, defaults.serverAddress)
        assertEquals("default turnip", defaults.vulkanDriver)
        assertEquals(false, defaults.zinkPreferSystemDriver)
        assertEquals(false, defaults.sfpewPluginLayer)
        assertEquals(false, defaults.sfpewRelaxedContext)

        // Giá trị truyền rõ ràng thắng và được chuẩn hoá/trim.
        val custom = ZalithMappings.buildPlan(
            LaunchRequest(
                "P", "1.21.4", "fabric", "Java 21", 2f, "Vulkan (Zink)",
                serverAddress = " play.example.net:25565 ",
                jvmArgs = "  -Dfile.encoding=UTF-8 -XX:+UseG1GC  ",
                vulkanDriver = " Default Turnip ",
                zinkPreferSystemDriver = true,
                sfpewPluginLayer = true,
                sfpewRelaxedContext = true
            )
        )
        assertEquals("-Dfile.encoding=UTF-8 -XX:+UseG1GC", custom.jvmArgs)
        assertEquals("play.example.net:25565", custom.serverAddress)
        assertEquals("default turnip", custom.vulkanDriver)
        assertEquals(true, custom.zinkPreferSystemDriver)
        assertEquals(true, custom.sfpewPluginLayer)
        assertEquals(true, custom.sfpewRelaxedContext)

        // Id plugin driver thật (tên gói) được giữ nguyên qua buildPlan.
        val plugin = ZalithMappings.buildPlan(
            LaunchRequest(
                "P", "1.21.4", "fabric", "Java 21", 2f, "Vulkan Native",
                vulkanDriver = "org.example.fclturnip"
            )
        )
        assertEquals("org.example.fclturnip", plugin.vulkanDriver)
    }

    @Test
    fun vulkanDriverMappingUsesOnlyRealZalithIds() {
        // Lựa chọn UI duy nhất luôn có mặt map đúng id Zalith thật.
        assertEquals(1, ZalithMappings.VULKAN_DRIVER_OPTIONS.size)
        assertEquals("default turnip", ZalithMappings.VULKAN_DRIVER_OPTIONS[0].value)
        assertEquals(
            "default turnip",
            ZalithMappings.normalizeVulkanDriver(ZalithMappings.VULKAN_DRIVER_OPTIONS[0].value)
        )
        // Trống/null/chuỗi lạ (kể cả "system" bịa — Zalith không có id đó) -> mặc định đóng gói.
        assertEquals("default turnip", ZalithMappings.normalizeVulkanDriver(null))
        assertEquals("default turnip", ZalithMappings.normalizeVulkanDriver(""))
        assertEquals("default turnip", ZalithMappings.normalizeVulkanDriver("  "))
        assertEquals("default turnip", ZalithMappings.normalizeVulkanDriver("system"))
        assertEquals("default turnip", ZalithMappings.normalizeVulkanDriver("không phải driver"))
        assertEquals("default turnip", ZalithMappings.normalizeVulkanDriver(" DEFAULT TURNIP "))
        // Id plugin driver là tên gói APK -> giữ nguyên (DriverPluginManager đặt id = packageName).
        assertEquals(
            "com.example.turnipdriver",
            ZalithMappings.normalizeVulkanDriver(" com.example.turnipdriver ")
        )
        assertEquals(
            ZalithMappings.VULKAN_DRIVER_OPTIONS[0].label,
            ZalithMappings.vulkanDriverLabel("default turnip")
        )
        assertEquals(
            "com.example.turnipdriver",
            ZalithMappings.vulkanDriverLabel("com.example.turnipdriver")
        )
        assertEquals(
            ZalithMappings.VULKAN_DRIVER_OPTIONS[0].label,
            ZalithMappings.vulkanDriverLabel(null)
        )
    }

    @Test
    fun driverSettingsRelevanceFollowsRendererLabels() {
        // Driver Vulkan: chỉ hai renderer Vulkan của Ellen qua đường Mesa/Turnip.
        assertTrue(ZalithMappings.rendererUsesVulkanDriver("Vulkan (Zink)"))
        assertTrue(ZalithMappings.rendererUsesVulkanDriver("Vulkan Native"))
        assertTrue(!ZalithMappings.rendererUsesVulkanDriver("OpenGL ES"))
        assertTrue(!ZalithMappings.rendererUsesVulkanDriver("ANGLE"))
        assertTrue(!ZalithMappings.rendererUsesVulkanDriver("VirGL"))
        assertTrue(!ZalithMappings.rendererUsesVulkanDriver(""))
        // Ưu tiên driver hệ thống: chỉ Kopper Zink (needsZinkDriverOverride).
        assertTrue(ZalithMappings.rendererUsesZinkSystemDriverPreference("Vulkan (Zink)"))
        assertTrue(!ZalithMappings.rendererUsesZinkSystemDriverPreference("Vulkan Native"))
        assertTrue(!ZalithMappings.rendererUsesZinkSystemDriverPreference("ANGLE"))
        // SFPEW trong nhóm chọn được: MobileGlues (ANGLE) khai supportsSfpewByDefault.
        assertTrue(ZalithMappings.rendererUsesSfpew("ANGLE"))
        assertTrue(!ZalithMappings.rendererUsesSfpew("Vulkan (Zink)"))
        assertTrue(!ZalithMappings.rendererUsesSfpew("OpenGL ES"))
    }

    @Test
    fun instanceSyncSkipsDisabledPacksAndMods() {
        val root = Files.createTempDirectory("ellen-sync-disabled").toFile()
        try {
            val sourceRoot = File(root, "files").apply { mkdirs() }
            val instanceDir = File(root, "instance").apply { mkdirs() }

            fun write(dir: File, name: String, bytes: Int) {
                dir.mkdirs()
                File(dir, name).writeBytes(ByteArray(bytes))
            }

            write(File(sourceRoot, "mods"), "on.jar", 3)
            write(File(sourceRoot, "mods"), "off.jar.disabled", 3)
            write(File(sourceRoot, "resourcepacks"), "on.zip", 4)
            write(File(sourceRoot, "resourcepacks"), "off.zip.disabled", 4)
            write(File(sourceRoot, "shaderpacks"), "s.zip", 5)
            write(File(sourceRoot, "shaderpacks"), "old.zip.disabled", 5)

            val plan = ZalithMappings.planInstanceContentSync(sourceRoot, instanceDir)
            assertEquals(setOf("on.jar", "on.zip", "s.zip"), plan.map { it.target.name }.toSet())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun sanitizeInstanceDirNameStripsSeparatorsDangerousAndControlChars() {
        // Tên thường: khoảng trắng thành _, chữ có dấu giữ nguyên.
        assertEquals("Hồ_sơ_Ellen", ZalithMappings.sanitizeInstanceDirName("Hồ sơ Ellen"))
        assertEquals("Sinh_Tồn", ZalithMappings.sanitizeInstanceDirName("  Sinh Tồn  "))
        assertEquals("a_b_c", ZalithMappings.sanitizeInstanceDirName("a\tb\nc"))
        // Mọi ký tự tách đường dẫn/nguy hiểm đều thành _.
        assertEquals(
            "a_b_c_d_e_f_g_h_i_j",
            ZalithMappings.sanitizeInstanceDirName("a/b\\c:d*e?f\"g<h>i|j")
        )
        // Dấu chấm cũng thành _ nên không còn "."/".." hay đuôi ẩn.
        assertEquals("evil", ZalithMappings.sanitizeInstanceDirName("../evil"))
        assertEquals("a__b", ZalithMappings.sanitizeInstanceDirName("..a..b.."))
        // Rỗng / toàn khoảng trắng / toàn ký tự cấm -> tên mặc định.
        assertEquals("profile", ZalithMappings.sanitizeInstanceDirName(""))
        assertEquals("profile", ZalithMappings.sanitizeInstanceDirName("   "))
        assertEquals("profile", ZalithMappings.sanitizeInstanceDirName("///"))
        assertEquals("profile", ZalithMappings.sanitizeInstanceDirName("***???"))
        assertEquals("profile", ZalithMappings.sanitizeInstanceDirName("."))
        assertEquals("profile", ZalithMappings.sanitizeInstanceDirName(".."))
        assertEquals("profile", ZalithMappings.sanitizeInstanceDirName("___"))
        // Giới hạn độ dài và bất biến an toàn cho mọi mẫu trên.
        assertEquals(64, ZalithMappings.sanitizeInstanceDirName("a".repeat(100)).length)
        for (sample in listOf("", "a/b", "..", "a\\b", " tên lạ! ", ".hidden")) {
            val cleaned = ZalithMappings.sanitizeInstanceDirName(sample)
            assertTrue("không chứa phân tách: $cleaned", !cleaned.contains('/') && !cleaned.contains('\\'))
            assertTrue("không phải . hay ..: $cleaned", cleaned != "." && cleaned != "..")
            assertTrue("không rỗng: $cleaned", cleaned.isNotBlank())
        }
    }

    @Test
    fun resolveGameHomeUsesFilesDirUnlessProfileIsolated() {
        val filesDir = Files.createTempDirectory("ellen-gamehome").toFile()
        try {
            val shared = EllenPlayerProfile(name = "Hồ sơ Ellen", version = "1.21.4")
            assertTrue(!shared.isolated)
            assertEquals(filesDir, ZalithMappings.resolveGameHome(filesDir, shared))

            val isolated = shared.copy(isolated = true)
            assertEquals(
                File(File(filesDir, "instances"), "Hồ_sơ_Ellen"),
                ZalithMappings.resolveGameHome(filesDir, isolated)
            )
            // Tên nguy hiểm được chuẩn hoá trước khi thành thư mục con.
            val dangerous = EllenPlayerProfile(name = "A/B\\C", version = "1.21.4", isolated = true)
            val dangerousHome = ZalithMappings.resolveGameHome(filesDir, dangerous)
            assertEquals(File(File(filesDir, "instances"), "A_B_C"), dangerousHome)
            assertEquals("instances", dangerousHome.parentFile?.name)
            // Tên toàn ký tự cấm -> instance mặc định "profile".
            val blankish = EllenPlayerProfile(name = "///", version = "1.21.4", isolated = true)
            assertEquals(
                File(File(filesDir, "instances"), "profile"),
                ZalithMappings.resolveGameHome(filesDir, blankish)
            )
            // Xác định và phân biệt theo tên: cùng hồ sơ -> cùng thư mục, khác tên -> khác thư mục.
            assertEquals(
                ZalithMappings.resolveGameHome(filesDir, isolated),
                ZalithMappings.resolveGameHome(filesDir, isolated.copy())
            )
            assertNotEquals(
                ZalithMappings.resolveGameHome(filesDir, isolated),
                ZalithMappings.resolveGameHome(filesDir, isolated.copy(name = "Hồ sơ khác"))
            )
        } finally {
            filesDir.deleteRecursively()
        }
    }

    @Test
    fun instanceSyncPlansCopiesIntoResolvedIsolatedGameHome() {
        // Phase 14 nối resolveGameHome với planInstanceContentSync sẵn có (Phase 4):
        // đích là instances/<tên>/ khác nguồn filesDir nên file còn bật được chép vào.
        val root = Files.createTempDirectory("ellen-sync-phase14").toFile()
        try {
            val sourceRoot = File(root, "files").apply { mkdirs() }
            val profile = EllenPlayerProfile(
                name = "Sinh Tồn", version = "1.21.4", isolated = true
            )
            val instanceDir = ZalithMappings.resolveGameHome(sourceRoot, profile)
            assertEquals(File(File(sourceRoot, "instances"), "Sinh_Tồn"), instanceDir)

            fun write(subDir: String, name: String, bytes: Int) {
                val dir = File(sourceRoot, subDir).apply { mkdirs() }
                File(dir, name).writeBytes(ByteArray(bytes))
            }
            write("mods", "on.jar", 3)
            write("mods", "off.jar.disabled", 3)
            write("resourcepacks", "on.zip", 4)
            write("resourcepacks", "off.zip.disabled", 4)
            write("shaderpacks", "s.zip", 5)

            val plan = ZalithMappings.planInstanceContentSync(sourceRoot, instanceDir)
            assertEquals(setOf("on.jar", "on.zip", "s.zip"), plan.map { it.target.name }.toSet())
            assertTrue(plan.all { it.target.path.startsWith(instanceDir.path + File.separator) })
            assertTrue(plan.all { it.source.path.startsWith(sourceRoot.path + File.separator) })

            // Không isolated: gameHome chính là nguồn nên kế hoạch rỗng như trước Phase 14.
            val sharedHome = ZalithMappings.resolveGameHome(
                sourceRoot, profile.copy(isolated = false)
            )
            assertEquals(sourceRoot, sharedHome)
            assertTrue(ZalithMappings.planInstanceContentSync(sourceRoot, sharedHome).isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun pickPreferredMicrosoftAccountDesiredWinsElseNewestUsable() {
        val now = 1_700_000_000_000L
        fun ms(profileId: String, username: String, expiresAt: Long) =
            ZalithMappings.StoredAccountSnapshot(
                uniqueUUID = "unique-$username",
                username = username,
                profileId = profileId,
                accountTypeTag = ZalithMappings.ACCOUNT_TYPE_MICROSOFT,
                expiresAt = expiresAt,
                accessToken = "sample-access-token",
                clientToken = "client-sample",
                refreshToken = "sample-refresh-token",
                xUid = "xuid-sample"
            )

        val older = ms("069a79f444e94726a5befca90e38aaf5", "OlderPlayer", now + 3_600_000L)
        val newer = ms("84a4a6b44e94726a5befca90e38aaf61", "NewerPlayer", now + 7_200_000L)

        // Đúng người dùng đã chọn thắng dù người kia mới hạn hơn; so khớp
        // không phụ thuộc dấu gạch/chữ hoa của profileId đã lưu trong settings.
        assertEquals(older, ZalithMappings.pickPreferredMicrosoftAccount(
            listOf(newer, older), "069A79F4-44E9-4726-A5BE-FCA90E38AAF5", now
        ))
        // Không có người khớp (trống/null/không có trong danh sách) -> mới nhất còn hạn.
        assertEquals(newer, ZalithMappings.pickPreferredMicrosoftAccount(listOf(older, newer), "", now))
        assertEquals(newer, ZalithMappings.pickPreferredMicrosoftAccount(listOf(older, newer), null, now))
        assertEquals(newer, ZalithMappings.pickPreferredMicrosoftAccount(
            listOf(older, newer), "ffffffffffffffffffffffffffffffff", now
        ))
        // Người đã chọn đã hết hạn nhưng còn người khác dùng thẳng được ->
        // mới nhất còn hạn thắng (engine chỉ thử refresh khi không còn ai dùng thẳng).
        val expiredDesired = older.copy(expiresAt = now - 1_000L)
        assertEquals(newer, ZalithMappings.pickPreferredMicrosoftAccount(
            listOf(expiredDesired, newer), older.profileId, now
        ))
        // Sát hạn trong biên an toàn 60 giây cũng không tính là còn dùng thẳng.
        assertEquals(newer, ZalithMappings.pickPreferredMicrosoftAccount(
            listOf(older.copy(expiresAt = now + 30_000L), newer), older.profileId, now
        ))
        // Danh sách rỗng -> null.
        assertEquals(null, ZalithMappings.pickPreferredMicrosoftAccount(emptyList(), older.profileId, now))
    }

    @Test
    fun pickPreferredMicrosoftAccountAllExpiredNullButRefreshCandidatePicksDesired() {
        val now = 1_700_000_000_000L
        fun ms(profileId: String, username: String, expiresAt: Long) =
            ZalithMappings.StoredAccountSnapshot(
                uniqueUUID = "unique-$username",
                username = username,
                profileId = profileId,
                accountTypeTag = ZalithMappings.ACCOUNT_TYPE_MICROSOFT,
                expiresAt = expiresAt,
                accessToken = "sample-access-token",
                refreshToken = "sample-refresh-token"
            )

        val desired = ms("069a79f444e94726a5befca90e38aaf5", "DesiredPlayer", now - 5_000L)
        val newestExpired = ms("84a4a6b44e94726a5befca90e38aaf61", "NewestExpired", now - 1_000L)
        val accounts = listOf(desired, newestExpired)

        // Tất cả hết hạn/sát hạn -> không ai dùng thẳng được -> null để
        // engine tự thử refresh hoặc rơi về LOCAL như Phase 6.
        assertEquals(null, ZalithMappings.pickPreferredMicrosoftAccount(accounts, desired.profileId, now))
        assertEquals(null, ZalithMappings.pickPreferredMicrosoftAccount(accounts, "", now))
        // Ứng viên refresh: đúng người đã chọn hết hạn vẫn thắng; không
        // chọn/không khớp thì mới nhất theo hạn hết.
        assertEquals(desired, ZalithMappings.pickMicrosoftRefreshCandidate(accounts, desired.profileId))
        assertEquals(newestExpired, ZalithMappings.pickMicrosoftRefreshCandidate(accounts, ""))
        assertEquals(newestExpired, ZalithMappings.pickMicrosoftRefreshCandidate(accounts, null))
        assertEquals(null, ZalithMappings.pickMicrosoftRefreshCandidate(emptyList(), desired.profileId))
    }

    @Test
    fun preferredMicrosoftChoiceNeverSelectsLocalAccount() {
        val now = 1_700_000_000_000L
        // LOCAL mồi: trùng profileId mong muốn, hạn xa nhất, thậm chí token
        // trông như token thật — vẫn không bao giờ được chọn làm Microsoft.
        val localDecoy = ZalithMappings.StoredAccountSnapshot(
            uniqueUUID = "local-unique",
            username = "LocalPlayer",
            profileId = "069a79f444e94726a5befca90e38aaf5",
            accountTypeTag = ZalithMappings.ACCOUNT_TYPE_LOCAL,
            expiresAt = now + 999_000_000L,
            accessToken = "sample-access-token",
            refreshToken = "sample-refresh-token"
        )
        val microsoft = ZalithMappings.StoredAccountSnapshot(
            uniqueUUID = "ms-unique",
            username = "RealMicrosoft",
            profileId = "84a4a6b44e94726a5befca90e38aaf61",
            accountTypeTag = ZalithMappings.ACCOUNT_TYPE_MICROSOFT,
            expiresAt = now + 3_600_000L,
            accessToken = "sample-access-token",
            refreshToken = "sample-refresh-token"
        )

        assertEquals(null, ZalithMappings.pickPreferredMicrosoftAccount(
            listOf(localDecoy), localDecoy.profileId, now
        ))
        assertEquals(null, ZalithMappings.pickMicrosoftRefreshCandidate(listOf(localDecoy), localDecoy.profileId))
        assertEquals(microsoft, ZalithMappings.pickPreferredMicrosoftAccount(
            listOf(localDecoy, microsoft), localDecoy.profileId, now
        ))
        // Tag viết thường/khác hoa thường vẫn nhận diện đúng loại.
        val microsoftLowerTag = microsoft.copy(accountTypeTag = "microsoft")
        assertEquals(microsoftLowerTag, ZalithMappings.pickPreferredMicrosoftAccount(
            listOf(localDecoy, microsoftLowerTag), "", now
        ))
        // Snapshot/toString không lộ token mẫu.
        assertTrue(!microsoft.toString().contains("sample-access-token"))
        assertTrue(!microsoft.toString().contains("sample-refresh-token"))
        // Chuyển đổi hai chiều snapshot <-> Microsoft giữ nguyên trường dữ liệu.
        val roundTrip = ZalithMappings.storedMicrosoftToSnapshot(
            ZalithMappings.snapshotToStoredMicrosoftAccount(microsoft)
        )
        assertEquals(microsoft, roundTrip)
    }

    @Test
    fun pickActiveLocalAccountPrefersStoredUuidThenName() {
        fun local(uniqueUUID: String, username: String) = ZalithMappings.StoredAccountSnapshot(
            uniqueUUID = uniqueUUID,
            username = username,
            profileId = "000000000000000000000000000000${uniqueUUID.length}",
            accountTypeTag = ZalithMappings.ACCOUNT_TYPE_LOCAL
        )
        fun microsoft(uniqueUUID: String, username: String) = ZalithMappings.StoredAccountSnapshot(
            uniqueUUID = uniqueUUID,
            username = username,
            profileId = "069a79f444e94726a5befca90e38aaf5",
            accountTypeTag = ZalithMappings.ACCOUNT_TYPE_MICROSOFT
        )

        val ellen = local("uuid-ellen", "EllenPlayer")
        val steve = local("uuid-steve", "Steve_2026")
        val microsoftSameName = microsoft("uuid-ms", "EllenPlayer")
        val all = listOf(microsoftSameName, ellen, steve)

        // uniqueUUID đã lưu trong settings thắng trùng tên.
        assertEquals(steve, ZalithMappings.pickActiveLocalAccount(all, "uuid-steve", "EllenPlayer"))
        // Không khớp UUID/không có UUID -> trùng tên offline (không phân biệt hoa thường).
        assertEquals(ellen, ZalithMappings.pickActiveLocalAccount(all, "uuid-khong-co", "ellenplayer"))
        assertEquals(ellen, ZalithMappings.pickActiveLocalAccount(all, "", " EllenPlayer "))
        // Microsoft trùng tên/UUID không bao giờ thành Local đang dùng.
        assertEquals(null, ZalithMappings.pickActiveLocalAccount(listOf(microsoftSameName), "uuid-ms", "EllenPlayer"))
        // Không có gì khớp/trống -> null (engine tạo account offline tạm như cũ).
        assertEquals(null, ZalithMappings.pickActiveLocalAccount(all, "", ""))
        assertEquals(null, ZalithMappings.pickActiveLocalAccount(all, null, null))
        assertEquals(null, ZalithMappings.pickActiveLocalAccount(emptyList(), "uuid-ellen", "EllenPlayer"))
    }

    @Test
    fun profileIdNormalizationMatchesDashedAndBracedForms() {
        assertEquals(
            "069a79f444e94726a5befca90e38aaf5",
            ZalithMappings.normalizeProfileId(" {069A79F4-44E9-4726-A5BE-FCA90E38AAF5} ")
        )
        assertEquals("", ZalithMappings.normalizeProfileId(null))
        assertEquals("", ZalithMappings.normalizeProfileId("  "))
        assertTrue(ZalithMappings.profileIdsMatch(
            "069a79f444e94726a5befca90e38aaf5", "069A79F4-44E9-4726-A5BE-FCA90E38AAF5"
        ))
        assertTrue(!ZalithMappings.profileIdsMatch("", ""))
        assertTrue(!ZalithMappings.profileIdsMatch(null, "069a79f444e94726a5befca90e38aaf5"))
        assertTrue(!ZalithMappings.profileIdsMatch(
            "069a79f444e94726a5befca90e38aaf5", "84a4a6b44e94726a5befca90e38aaf61"
        ))
    }

    @Test
    fun skinImageProblemRejectsOversizeUnreadableAndWrongSizes() {
        val max = ZalithMappings.MAX_SKIN_FILE_BYTES
        assertEquals(2L * 1024L * 1024L, max)
        // Chuẩn dáng skin Zalith chấp nhận: 64x64 hiện đại và 64x32 cổ điển.
        assertEquals(null, ZalithMappings.skinImageProblem(12_345L, 64, 64))
        assertEquals(null, ZalithMappings.skinImageProblem(max, 64, 64))
        assertEquals(null, ZalithMappings.skinImageProblem(12_345L, 64, 32))
        // Quá 2MB bị từ chối trước cả khi xét kích thước ảnh.
        assertEquals(
            ZalithMappings.SkinImageProblem.TOO_LARGE,
            ZalithMappings.skinImageProblem(max + 1L, 64, 64)
        )
        assertEquals(
            ZalithMappings.SkinImageProblem.TOO_LARGE,
            ZalithMappings.skinImageProblem(max + 1L, 128, 128)
        )
        // Không đọc được bounds (hỏng/không phải ảnh) hoặc dung lượng âm bất thường.
        assertEquals(
            ZalithMappings.SkinImageProblem.UNREADABLE,
            ZalithMappings.skinImageProblem(100L, 0, 0)
        )
        assertEquals(
            ZalithMappings.SkinImageProblem.UNREADABLE,
            ZalithMappings.skinImageProblem(-1L, 64, 64)
        )
        // Đọc được nhưng không đúng chuẩn Minecraft.
        assertEquals(
            ZalithMappings.SkinImageProblem.UNSUPPORTED_SIZE,
            ZalithMappings.skinImageProblem(100L, 128, 128)
        )
        assertEquals(
            ZalithMappings.SkinImageProblem.UNSUPPORTED_SIZE,
            ZalithMappings.skinImageProblem(100L, 64, 16)
        )
        assertEquals(
            ZalithMappings.SkinImageProblem.UNSUPPORTED_SIZE,
            ZalithMappings.skinImageProblem(100L, 32, 32)
        )
    }

    @Test
    fun skinFaceCropIsHeadFrontOnlyForStandardSkinSizes() {
        val expected = ZalithMappings.SkinCropRect(x = 8, y = 8, width = 8, height = 8)
        assertEquals(expected, ZalithMappings.skinFaceCrop(64, 64))
        assertEquals(expected, ZalithMappings.skinFaceCrop(64, 32))
        assertEquals(null, ZalithMappings.skinFaceCrop(128, 128))
        assertEquals(null, ZalithMappings.skinFaceCrop(64, 16))
        assertEquals(null, ZalithMappings.skinFaceCrop(0, 0))
    }

    @Test
    fun startedResultExistsAlongsideFailedAndNotReady() {
        val results: List<LaunchResult> = listOf(
            LaunchResult.Started,
            LaunchResult.EngineNotReady,
            LaunchResult.Failed("lỗi thử")
        )
        assertEquals(3, results.size)
        assertEquals("lỗi thử", (results[2] as LaunchResult.Failed).reason)
        assertTrue(results[0] === LaunchResult.Started)
    }
}
