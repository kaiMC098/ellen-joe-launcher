package com.israadev.nuxlauncher.core.update

import android.content.Context
import com.israadev.nuxlauncher.core.manifest.MojangManifestService
import com.israadev.nuxlauncher.core.mods.ModUpdatePlanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * So sánh phiên bản dạng số (1.20.4, 1.21). Snapshot/pre-release (24w10a, 1.21-rc1)
 * không được coi là release mới hơn.
 */
internal fun hasNewerVersion(current: String, latest: String): Boolean {
    val currentParts = parseReleaseSegments(current) ?: return false
    val latestParts = parseReleaseSegments(latest) ?: return false
    val max = maxOf(currentParts.size, latestParts.size)
    for (i in 0 until max) {
        val c = currentParts.getOrElse(i) { 0 }
        val l = latestParts.getOrElse(i) { 0 }
        if (l != c) return l > c
    }
    return false
}

private fun parseReleaseSegments(version: String): List<Int>? {
    val trimmed = version.trim()
    if (trimmed.isEmpty()) return null
    // Chỉ chấp nhận release thuần số (vd 1.21.1). Snapshot/pre-release bị loại.
    if (!trimmed.all { it.isDigit() || it == '.' }) return null
    val parts = trimmed.split('.')
    if (parts.isEmpty() || parts.any { it.isEmpty() }) return null
    return parts.map { it.toIntOrNull() ?: return null }
}

/** Thông tin cập nhật nội dung (phiên bản MC/modpack) để hiện dialog riêng. */
data class ContentUpdateInfo(
    val currentMcVersion: String,
    val latestMcVersion: String
)

/**
 * Checker nhẹ cho cập nhật nội dung (phiên bản Minecraft/modpack).
 * Không chồng lên luồng cập nhật launcher ([UpdateManager]).
 */
object ContentUpdateChecker {
    private const val PREFS = "content_update_prefs"
    private const val KEY_DISMISSED_LATEST = "dismissed_mc_latest"

    private val _promptOpen = MutableStateFlow(false)
    val promptOpen: StateFlow<Boolean> = _promptOpen.asStateFlow()

    private val _info = MutableStateFlow<ContentUpdateInfo?>(null)
    val info: StateFlow<ContentUpdateInfo?> = _info.asStateFlow()

    private var lastCheckMs: Long = 0L
    @Volatile
    private var dismissedLatest: String? = null

    fun dismiss(context: Context? = null) {
        val latest = _info.value?.latestMcVersion
        if (!latest.isNullOrBlank()) {
            dismissedLatest = latest
            context?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                ?.edit()?.putString(KEY_DISMISSED_LATEST, latest)?.apply()
        }
        _promptOpen.value = false
    }

    fun openPrompt() {
        if (_info.value == null) return
        _promptOpen.value = true
    }

    /**
     * Kiểm tra phiên bản Minecraft release mới nhất. Chỉ báo khi có release mới hơn
     * và không chồng lên dialog update launcher.
     */
    suspend fun checkMcVersion(context: Context, currentMcVersion: String, nowMs: Long = System.currentTimeMillis()) {
        if (currentMcVersion.isBlank()) return
        if (dismissedLatest == null) {
            dismissedLatest = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_DISMISSED_LATEST, null)
        }
        if (!ModUpdatePlanner.isCheckDue(lastCheckMs, nowMs)) return
        lastCheckMs = nowMs
        val manifest = MojangManifestService.getVersionManifest().getOrNull() ?: return
        val latest = manifest.latest.release
        if (hasNewerVersion(currentMcVersion, latest)) {
            _info.value = ContentUpdateInfo(currentMcVersion = currentMcVersion, latestMcVersion = latest)
        } else {
            // Nếu đang ở bản mới nhất thì xóa thông báo cũ.
            val old = _info.value
            if (old != null && !hasNewerVersion(currentMcVersion, old.latestMcVersion)) {
                _info.value = null
                _promptOpen.value = false
            }
        }
    }

    /** Hiện dialog nếu có bản mới, chưa bị user bỏ qua, và dialog launcher không đang mở. */
    fun showIfAvailable(launcherPromptOpen: Boolean) {
        val info = _info.value ?: return
        if (launcherPromptOpen) return
        if (info.latestMcVersion == dismissedLatest) return
        _promptOpen.value = true
    }
}
