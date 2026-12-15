package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.engine.AmethystGameEngine
import com.ellenjoe.launcher.data.engine.LaunchRequest
import com.ellenjoe.launcher.data.engine.LaunchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    @Test
    fun placeholderEngineHonestlyReportsNotReady() {
        val engine = AmethystGameEngine()
        val result = engine.launch(
            LaunchRequest(
                profileName = "Hồ sơ Ellen",
                version = "1.21.4",
                loader = "fabric",
                javaRuntime = "Java 21",
                ramGB = 2f,
                renderer = "OpenGL ES"
            )
        )
        assertTrue(result is LaunchResult.EngineNotReady)
        assertTrue(engine.name.contains("giai đoạn 2"))
    }

    @Test
    fun launchRequestKeepsServerAddressOptional() {
        val request = LaunchRequest("P", "1.20.1", "forge", "Java 17", 3f, "Vulkan (Zink)", "play.example.net:25565")
        assertEquals("play.example.net:25565", request.serverAddress)
    }
}
