package com.israadev.nuxlauncher.core.assistant

import com.israadev.nuxlauncher.core.settings.SettingsManager

/**
 * Saran performa lokal (tanpa AI) dari kemampuan HP. Dipakai sebagai isi kartu "Saran performa"
 * dan sebagai bahan pertanyaan ke asisten. Murni Kotlin: daftar renderer dan katalog mod diberikan
 * pemanggil (UI mengambilnya dari NuxRendererRegistry dan SmartModPacks).
 */
data class DeviceSpecs(
    val totalRamMb: Int,
    val cpuCores: Int,
    val screenMinSidePx: Int = 0,
    val androidSdk: Int = 0,
    /** "Adreno", "Mali", atau kosong bila tidak dikenal. Ditentukan UI dari NuxVersionUtils. */
    val gpuVendor: String = "",
    val mcVersion: String = "",
    // Nilai pengaturan sekarang, untuk tahu apa yang benar-benar perlu diubah.
    val currentRamMb: Int? = null,
    val currentResolutionRatio: Int? = null,
    val currentFpsCap: Int? = null,
    val currentRendererId: String? = null
)

/** Renderer yang RELEVAN untuk instance ini (UI sudah menyaring versi MC yang cocok). */
data class RendererOption(
    val id: String,
    val displayName: String,
    val summary: String,
    val requiresVulkan: Boolean = false,
    val adrenoRecommended: Boolean = false,
    val maliRecommended: Boolean = false
)

enum class PerfTopic { RAM, RESOLUTION, FPS, RENDERER, MOD }

data class PerfSuggestion(val topic: PerfTopic, val title: String, val detail: String)

object AssistantPerfSuggester {

    /**
     * Saran berurutan yang paling penting lebih dulu: RAM, resolusi, renderer, batas FPS, lalu mod
     * penghemat FPS. [renderers] sebaiknya hanya yang didukung versi MC instance; [modIdeas] berisi
     * pasangan nama-ringkasan (mis. katalog Fix Lag SmartModPacks).
     */
    fun suggest(
        specs: DeviceSpecs,
        renderers: List<RendererOption> = emptyList(),
        modIdeas: List<Pair<String, String>> = emptyList(),
        limit: Int = 8
    ): List<PerfSuggestion> {
        val out = mutableListOf<PerfSuggestion>()

        val ram = SettingsManager.recommendedRamMb(specs.totalRamMb)
        if (specs.currentRamMb == null || specs.currentRamMb != ram) {
            val note = when {
                specs.currentRamMb == null -> ""
                specs.currentRamMb > ram ->
                    " Sekarang ${specs.currentRamMb} MB; lebih besar tidak selalu lebih cepat dan game bisa ditutup Android."
                else -> " Sekarang ${specs.currentRamMb} MB, bisa dinaikkan."
            }
            out += PerfSuggestion(
                PerfTopic.RAM,
                "RAM game: $ram MB",
                "Dari total RAM HP ${specs.totalRamMb} MB.$note"
            )
        }

        if (specs.screenMinSidePx > 0) {
            val ratio = SettingsManager.recommendedResolutionRatio(specs.totalRamMb, specs.screenMinSidePx)
            if (specs.currentResolutionRatio == null || specs.currentResolutionRatio != ratio) {
                out += PerfSuggestion(
                    PerfTopic.RESOLUTION,
                    "Skala resolusi: $ratio%",
                    "Layar ${specs.screenMinSidePx} px di sisi terpendek. Lebih kecil = FPS lebih tinggi, gambar lebih buram."
                )
            }
        }

        if (renderers.isNotEmpty()) {
            val pick = pickRenderer(specs.gpuVendor, renderers)
            if (pick != null && !pick.id.equals(specs.currentRendererId, ignoreCase = true)) {
                out += PerfSuggestion(
                    PerfTopic.RENDERER,
                    "Renderer: ${pick.displayName}",
                    "${pick.summary} (id: ${pick.id})"
                )
            }
        }

        val fps = suggestedFpsCap(specs.totalRamMb)
        if (specs.currentFpsCap == null || specs.currentFpsCap == 0 || specs.currentFpsCap > fps) {
            out += PerfSuggestion(
                PerfTopic.FPS,
                "Batas FPS: $fps",
                "Menahan FPS membuat panas dan pemakaian baterai lebih terkendali di HP ini."
            )
        }

        for ((name, summary) in modIdeas.take(3)) {
            out += PerfSuggestion(PerfTopic.MOD, "Mod FPS: $name", summary)
        }

        return out.take(limit.coerceAtLeast(0))
    }

    /** Rekomendasi kasar batas FPS dari RAM: HP kecil 60, sedang 90, besar 120. */
    fun suggestedFpsCap(totalRamMb: Int): Int = when {
        totalRamMb < 4096 -> 60
        totalRamMb < 6144 -> 90
        else -> 120
    }

    private fun pickRenderer(gpuVendor: String, renderers: List<RendererOption>): RendererOption? {
        val candidates = renderers.filter { !it.id.equals("auto", ignoreCase = true) }
        if (candidates.isEmpty()) return null
        val vendor = gpuVendor.lowercase()
        return when {
            vendor.contains("adreno") ->
                candidates.firstOrNull { it.adrenoRecommended } ?: candidates.firstOrNull { it.id == "krypton" }
            vendor.contains("mali") ->
                candidates.firstOrNull { it.maliRecommended } ?: candidates.firstOrNull { it.id == "krypton" }
            else -> candidates.firstOrNull { it.id == "krypton" } ?: candidates.first()
        }
    }
}
