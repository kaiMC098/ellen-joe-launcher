package com.russoviller.cryogenic.ui.screens.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import com.russoviller.cryogenic.bridge.GameLogHub
import com.russoviller.cryogenic.bridge.LoggerBridge

/** Em que parte da abertura o jogo está, lido do próprio log dele (nada inventado). */
internal enum class BootStage { JAVA, LOADER, MODS, RENDERER, MINECRAFT }

internal object BootLog {
    private val loader = Regex("FabricLoader|Fabric Loader|KnotClient|Quilt Loader|QuiltLoader|ModLauncher|modlauncher|LaunchWrapper|launchwrapper|FMLLoader|NeoForge|BootstrapLauncher|Loading Minecraft \\S+ with")
    private val mods = Regex("Loading \\d+ mods|SpongePowered MIXIN|Mixin config|\\[mixin|Forge Mod Loader|Found mod file|Compatibility level set")
    private val renderer = Regex("Backend library|LWJGL [Vv]ersion|Render thread|OpenGL (version|Renderer|Vendor)|GL_RENDERER|Created Vulkan|Using (optional )?GL|Setting user:|Initializing (OpenGL|Vulkan)")
    private val minecraft = Regex("Reloading ResourceManager|Created: \\d+x\\d+|Sound engine started|OpenAL initialized|Narrator library")

    fun stageOf(text: String): BootStage? = when {
        minecraft.containsMatchIn(text) -> BootStage.MINECRAFT
        renderer.containsMatchIn(text) -> BootStage.RENDERER
        mods.containsMatchIn(text) -> BootStage.MODS
        loader.containsMatchIn(text) -> BootStage.LOADER
        else -> null
    }
}

/** A etapa atual; só anda para a frente. */
@Composable
internal fun rememberBootStage(): State<Int> {
    val stage = remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val lock = Any(); var tail = ""
        val watcher = LoggerBridge.EventLogListener { chunk ->
            if (chunk.isNullOrEmpty() || stage.intValue >= BootStage.MINECRAFT.ordinal) return@EventLogListener
            val text = synchronized(lock) { (tail + chunk).also { tail = it.takeLast(160) } }
            BootLog.stageOf(text)?.let { if (it.ordinal > stage.intValue) stage.intValue = it.ordinal }
        }
        GameLogHub.addWatcher(watcher)
        onDispose { GameLogHub.removeWatcher(watcher) }
    }
    return stage
}
