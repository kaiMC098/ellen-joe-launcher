package com.israadev.nuxlauncher.core.assistant

/**
 * Penyusun pertanyaan untuk tiga fitur asisten. Semua teks yang dikirim lewat sini SUDAH
 * dibersihkan oleh [AssistantSanitizer] sebelum sampai ke [AssistantClient]; fungsi di sini hanya
 * merangkai, tidak mengirim apa pun.
 */
object AssistantPrompts {

    private const val STYLE =
        "Kamu asisten launcher Minecraft Java Edition untuk Android. Jawab dalam bahasa Indonesia, " +
            "singkat dan berurutan, dan jangan mengarang nama mod atau menu yang tidak ada."

    /** Menjelaskan crash dari log yang sudah dibersihkan. */
    fun explainCrash(
        log: String,
        deviceLine: String = "",
        exitInfo: String = ""
    ): AssistantPrompt = AssistantPrompt(
        system = "$STYLE Tugasmu menjelaskan penyebab crash dengan bahasa sederhana untuk pemula, " +
            "lalu memberi langkah perbaikan. Log sudah dibersihkan dari token, email, dan path; " +
            "jangan meminta data pribadi dari pengguna.",
        user = buildString {
            appendLine("Tolong jelaskan kenapa Minecraft/launcher saya crash, lalu beri langkah perbaikan satu per satu.")
            if (exitInfo.isNotBlank()) appendLine("Status keluar: $exitInfo")
            if (deviceLine.isNotBlank()) appendLine("Perangkat: $deviceLine")
            appendLine()
            appendLine("Log (sudah dibersihkan):")
            append(log.trim())
        }
    )

    /** Meminta penjelasan atas saran performa lokal untuk HP ini. */
    fun tunePerformance(specs: DeviceSpecs, suggestions: List<PerfSuggestion>): AssistantPrompt {
        val device = buildString {
            append("RAM HP ${specs.totalRamMb} MB, ${specs.cpuCores} inti CPU")
            if (specs.androidSdk > 0) append(", Android SDK ${specs.androidSdk}")
            if (specs.gpuVendor.isNotBlank()) append(", GPU ${specs.gpuVendor}")
            if (specs.mcVersion.isNotBlank()) append(", Minecraft ${specs.mcVersion}")
            if (specs.currentRendererId != null) append(", renderer ${specs.currentRendererId}")
        }
        return AssistantPrompt(
            system = "$STYLE Fokus pada RAM, renderer, dan FPS. Jangan menyarankan memasang mod di luar daftar yang diberikan.",
            user = buildString {
                appendLine("HP saya: $device")
                appendLine("Saran yang sudah dihitung launcher:")
                suggestions.forEach { appendLine("- ${it.title}: ${it.detail}") }
                appendLine()
                appendLine("Urutkan saran mana yang paling berdampak, jelaskan alasannya, dan beri 2-3 langkah aman untuk dicoba.")
            }
        )
    }

    /** Panduan singkat pemakaian launcher. */
    fun usageGuidance(question: String, appContext: String = ""): AssistantPrompt = AssistantPrompt(
        system = "$STYLE Kamu menjawab pertanyaan tentang cara memakai Ellen Joe Launcher " +
            "(instance, mod, kontrol, HUD, .ejmod, pengaturan). Jangan menyuruh pengguna mengubah berkas sistem.",
        user = buildString {
            if (appContext.isNotBlank()) appendLine("Konteks launcher: $appContext")
            appendLine("Pertanyaan: ${question.trim()}")
        }
    )
}
