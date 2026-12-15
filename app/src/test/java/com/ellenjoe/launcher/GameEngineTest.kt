package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.engine.LaunchRequest
import com.ellenjoe.launcher.data.engine.LaunchResult
import com.ellenjoe.launcher.data.engine.ZalithMappings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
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
                offlineName = "EllenPlayer"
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
