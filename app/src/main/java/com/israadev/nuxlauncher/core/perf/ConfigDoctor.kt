package com.israadev.nuxlauncher.core.perf

import android.content.Context
import android.os.StatFs
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.mods.SmartModPacks
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager
import com.israadev.nuxlauncher.core.settings.SettingsManager
import java.io.File
import java.util.zip.ZipFile

/**
 * Công cụ kiểm tra cấu hình launcher & instance, phát hiện lỗi tiềm ẩn và cung cấp sửa lỗi tự động.
 */
object ConfigDoctor {

    data class DiagnosticIssue(
        val id: String,
        val title: String,
        val detail: String,
        val severity: Severity,
        val fixLabel: String? = null,
        val autoFix: (suspend (Context) -> String)? = null
    )

    enum class Severity { OK, WARN, ERROR }

    fun inspect(context: Context, instance: Instance?): List<DiagnosticIssue> {
        val issues = mutableListOf<DiagnosticIssue>()
        val settings = SettingsManager.settings.value
        val totalRam = SettingsManager.getTotalDeviceMemoryMb(context)

        // 1. Kiểm tra RAM cấp cho game
        val maxSafeRam = (totalRam * 0.65).toInt().coerceAtLeast(1024)
        if (settings.ramMb > maxSafeRam) {
            issues += DiagnosticIssue(
                id = "ram_high",
                title = "RAM cấp cho game quá cao (${settings.ramMb} MB)",
                detail = "Máy có tổng $totalRam MB RAM; cấp quá cao dễ khiến hệ điều hành đóng game đột ngột.",
                severity = Severity.WARN,
                fixLabel = "Tối ưu RAM",
                autoFix = { ctx ->
                    val safe = (totalRam * 0.45).toInt().coerceIn(1024, 4096)
                    SettingsManager.updateSettings(ctx, SettingsManager.settings.value.copy(ramMb = safe))
                    "Đã đặt RAM về mức an toàn ($safe MB)"
                }
            )
        }

        // 2. Kiểm tra bộ nhớ trống
        val freeMb = try {
            StatFs(InstanceManager.getNuxDir(context).absolutePath).availableBytes / (1024L * 1024L)
        } catch (_: Throwable) {
            10_000L
        }
        if (freeMb < 800L) {
            issues += DiagnosticIssue(
                id = "storage_low",
                title = "Dung lượng trống thấp ($freeMb MB)",
                detail = "Nên giữ trống ít nhất 800 MB để tải thư viện, mod và lưu thế giới an toàn.",
                severity = if (freeMb < 400L) Severity.ERROR else Severity.WARN
            )
        }

        // 3. Kiểm tra Java Runtime cho instance
        if (instance != null) {
            val runtime = if (instance.javaRuntime != "auto") instance.javaRuntime
            else JavaRuntimeManager.getRecommendedRuntime(instance.mcVersion)
            val runtimeInstalled = JavaRuntimeManager.isRuntimeInstalled(context, runtime)
            if (!runtimeInstalled) {
                issues += DiagnosticIssue(
                    id = "java_missing",
                    title = "Chưa giải nén ${JavaRuntimeManager.getRuntimeDisplayName(runtime)}",
                    detail = "Instance ${instance.name} cần Java runtime này để khởi chạy.",
                    severity = Severity.WARN,
                    fixLabel = "Tải/Giải nén Java",
                    autoFix = { ctx ->
                        val result = JavaRuntimeManager.extractRuntime(ctx, runtime) { _, _ -> }
                        result.fold(
                            onSuccess = { "Đã chuẩn bị xong ${JavaRuntimeManager.getRuntimeDisplayName(runtime)}" },
                            onFailure = { "Lỗi chuẩn bị Java: ${it.message ?: "không rõ"}" }
                        )
                    }
                )
            }

            // 4. Kiểm tra tương thích Renderer với phiên bản Minecraft
            val effectiveRenderer = instance.overrideRenderer?.takeIf { it.isNotBlank() } ?: settings.selectedRenderer
            if (effectiveRenderer != "auto") {
                val info = NuxRendererRegistry.findRendererById(effectiveRenderer)
                if (!NuxRendererRegistry.isSupportedForVersion(info, instance.mcVersion)) {
                    issues += DiagnosticIssue(
                        id = "renderer_mismatch",
                        title = "Renderer ${info.displayName} không khớp MC ${instance.mcVersion}",
                        detail = "Có thể gây lỗi màn hình đen hoặc crash khi vào game.",
                        severity = Severity.ERROR,
                        fixLabel = "Đổi về Auto",
                        autoFix = { ctx ->
                            SettingsManager.updateSettings(ctx, SettingsManager.settings.value.copy(selectedRenderer = "auto"))
                            if (instance.overrideRenderer != null) {
                                InstanceManager.updateInstance(ctx, instance.copy(overrideRenderer = null))
                            }
                            "Đã chuyển renderer sang Auto (Tự động tối ưu)"
                        }
                    )
                }
            }

            // 5. Kiểm tra xung đột mod trong instance
            val conflicts = SmartModPacks.detectModConflicts(context, instance)
            conflicts.forEachIndexed { idx, conflict ->
                issues += DiagnosticIssue(
                    id = "mod_conflict_$idx",
                    title = conflict.title,
                    detail = conflict.description,
                    severity = Severity.WARN
                )
            }

            // 5b. Dependency mod thiếu (heuristic theo tên jar) - chỉ cảnh báo, không tự xóa mod
            val modsDirForDep = com.israadev.nuxlauncher.core.mods.NuxModManager.getTargetDir(context, instance, "mods")
            val jarNames = modsDirForDep.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".jar", ignoreCase = true) }
                ?.map { it.name.lowercase() } ?: emptyList()
            val hasCloth = jarNames.any { it.contains("cloth-config") || it.contains("cloth_config") }
            val needsCloth = jarNames.any { it.contains("modmenu") || it.contains("zoomify") }
            if (needsCloth && !hasCloth) {
                issues += DiagnosticIssue(
                    id = "missing_dep_cloth_config",
                    title = "Có thể thiếu Cloth Config API",
                    detail = "Một số mod (Mod Menu/Zoomify...) thường cần Cloth Config API. Hãy cài thêm nếu gặp crash.",
                    severity = Severity.WARN,
                    fixLabel = "Mở gợi ý mod",
                    autoFix = { _ ->
                        LauncherLog.event("ConfigDoctor", "Gợi ý sửa: thiếu Cloth Config API (không tự xóa mod)")
                        "Thiếu dependency mod: hãy cài Cloth Config API trong Gói mod thông minh (không tự xóa mod)."
                    }
                )
            }
        }

        // 6. Kiểm tra tệp game bị thiếu/hỏng ở instance đã tải
        if (instance != null && instance.isDownloaded) {
            val jarFile = File(InstanceManager.getVersionsDir(context), "${instance.mcVersion}/${instance.mcVersion}.jar")
            val jarMissing = !jarFile.exists() || jarFile.length() == 0L
            val jarCorrupt = !jarMissing && !isValidZip(jarFile)
            if (jarMissing || jarCorrupt) {
                issues += DiagnosticIssue(
                    id = "missing_jar",
                    title = if (jarCorrupt) "Tệp client ${instance.mcVersion}.jar bị hỏng" else "Thiếu tệp client ${instance.mcVersion}.jar",
                    detail = if (jarCorrupt) "Tệp game chính bị hỏng (không đọc được). Cần tải lại." else "Tệp game chính bị thiếu hoặc hỏng.",
                    severity = Severity.ERROR,
                    fixLabel = "Đánh dấu tải lại",
                    autoFix = { ctx ->
                        LauncherLog.event("ConfigDoctor", "Auto-fix: đánh dấu tải lại jar hỏng/thiếu cho ${instance.name}")
                        InstanceManager.updateInstance(ctx, instance.copy(isDownloaded = false))
                        "Đã đánh dấu cần tải lại — bấm Tải về ở Trang chủ (không xóa mod)."
                    }
                )
            }

            // 6b. Loader sai / thiếu phiên bản loader
            if (instance.loader != "vanilla" && instance.loaderVersion.isBlank()) {
                issues += DiagnosticIssue(
                    id = "loader_version_missing",
                    title = "Loader ${instance.loader} chưa có phiên bản",
                    detail = "Instance dùng loader ${instance.loader} nhưng thiếu loaderVersion. Có thể gây lỗi khi khởi chạy.",
                    severity = Severity.ERROR,
                    fixLabel = "Đặt lại loader",
                    autoFix = { ctx ->
                        LauncherLog.event("ConfigDoctor", "Auto-fix: reset loader metadata cho ${instance.name}")
                        InstanceManager.updateInstance(ctx, instance.copy(loader = "vanilla", loaderVersion = ""))
                        "Đã đặt lại loader về Vanilla. Hãy chọn lại loader ở trình chỉnh sửa instance (không xóa mod)."
                    }
                )
            }

            // 6c. Thư viện thiếu (thư mục libraries rỗng khi instance đã tải)
            val librariesDir = File(InstanceManager.getNuxDir(context), "libraries")
            val hasLibraries = librariesDir.exists() && (librariesDir.listFiles()?.isNotEmpty() == true)
            if (!hasLibraries) {
                issues += DiagnosticIssue(
                    id = "libraries_missing",
                    title = "Thiếu thư viện Minecraft",
                    detail = "Thư mục libraries trống hoặc không tồn tại; game có thể không khởi chạy được.",
                    severity = Severity.WARN,
                    fixLabel = "Đánh dấu tải lại",
                    autoFix = { ctx ->
                        LauncherLog.event("ConfigDoctor", "Auto-fix: libraries thiếu, đánh dấu tải lại ${instance.name}")
                        InstanceManager.updateInstance(ctx, instance.copy(isDownloaded = false))
                        "Đã đánh dấu cần tải lại thư viện — bấm Tải về ở Trang chủ."
                    }
                )
            }

            // 6d. File mod jar hỏng (zip không đọc được) - không tự xóa mod, chỉ cảnh báo + gợi ý
            val modsDir = com.israadev.nuxlauncher.core.mods.NuxModManager.getTargetDir(context, instance, "mods")
            val badMods = modsDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".jar", ignoreCase = true) && !isValidZip(it) }
                ?.map { it.name } ?: emptyList()
            if (badMods.isNotEmpty()) {
                issues += DiagnosticIssue(
                    id = "corrupt_mod_jars",
                    title = "Phát hiện ${badMods.size} mod jar bị hỏng",
                    detail = "File hỏng: ${badMods.take(3).joinToString(", ")}${if (badMods.size > 3) "..." else ""}. Hãy tải lại mod bị hỏng (không tự xóa).",
                    severity = Severity.WARN,
                    fixLabel = "Xem hướng dẫn",
                    autoFix = { _ ->
                        LauncherLog.event("ConfigDoctor", "Mod jar hỏng: ${badMods.joinToString(", ")} (không tự xóa)")
                        "Đã ghi nhận mod jar hỏng. Vui lòng xóa/tải lại thủ công: ${badMods.take(2).joinToString(", ")}"
                    }
                )
            }
        }

        if (issues.isEmpty()) {
            issues += DiagnosticIssue(
                id = "all_ok",
                title = "Cấu hình ổn định, không phát hiện lỗi",
                detail = "RAM ($totalRam MB máy / ${settings.ramMb} MB game), bộ nhớ trống ($freeMb MB) và renderer đều hợp lệ.",
                severity = Severity.OK
            )
        }
        return issues
    }

    private fun isValidZip(file: File): Boolean {
        return try {
            ZipFile(file).use { z -> z.entries().hasMoreElements(); true }
        } catch (_: Throwable) {
            false
        }
    }
}