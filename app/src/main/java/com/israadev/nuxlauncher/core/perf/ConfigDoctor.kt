package com.israadev.nuxlauncher.core.perf

import android.content.Context
import android.os.StatFs
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.mods.SmartModPacks
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager
import com.israadev.nuxlauncher.core.settings.SettingsManager
import java.io.File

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
        }

        // 6. Kiểm tra tệp game bị thiếu ở instance đã tải
        if (instance != null && instance.isDownloaded) {
            val jarFile = File(InstanceManager.getVersionsDir(context), "${instance.mcVersion}/${instance.mcVersion}.jar")
            if (!jarFile.exists() || jarFile.length() == 0L) {
                issues += DiagnosticIssue(
                    id = "missing_jar",
                    title = "Thiếu tệp client ${instance.mcVersion}.jar",
                    detail = "Tệp game chính bị thiếu hoặc hỏng.",
                    severity = Severity.ERROR,
                    fixLabel = "Đánh dấu tải lại",
                    autoFix = { ctx ->
                        InstanceManager.updateInstance(ctx, instance.copy(isDownloaded = false))
                        "Đã đánh dấu cần tải lại — bấm Tải về ở Trang chủ"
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
}
