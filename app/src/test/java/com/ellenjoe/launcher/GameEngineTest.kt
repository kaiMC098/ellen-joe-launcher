package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.engine.LaunchRequest
import com.ellenjoe.launcher.data.engine.LaunchResult
import com.ellenjoe.launcher.data.engine.SyncCandidate
import com.ellenjoe.launcher.data.engine.ZalithMappings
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
        // Loader không đi đường completer này / thiếu số phiên bản: không sinh tên.
        assertEquals(null, ZalithMappings.loaderVersionDirName("vanilla", "0.16.14", "1.21.4"))
        assertEquals(null, ZalithMappings.loaderVersionDirName("forge", "54.0.0", "1.21.4"))
        assertEquals(null, ZalithMappings.loaderVersionDirName("fabric", " ", "1.21.4"))
        assertEquals(null, ZalithMappings.loaderVersionDirName("fabric", "0.16.14", ""))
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
