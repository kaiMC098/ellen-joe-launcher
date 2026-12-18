package com.israadev.nuxlauncher.core.mods

import android.content.Context
import com.israadev.nuxlauncher.core.models.Instance

/** Kiểm tra range version MC đơn giản: "1.21+", "1.20.x", hoặc bản chính xác. */
internal fun supportsMcVersion(range: String, mc: String): Boolean {
    val r = range.trim()
    val v = mc.trim()
    if (r.isEmpty() || v.isEmpty()) return true
    if (r == "*" || r.equals("all", ignoreCase = true)) return true
    return when {
        r.endsWith("+") -> {
            val base = r.removeSuffix("+").trim()
            compareMcVersion(v, base) >= 0
        }
        r.endsWith(".x") || r.endsWith(".*") -> {
            val prefix = r.removeSuffix(".x").removeSuffix(".*").trim()
            v == prefix || v.startsWith("$prefix.")
        }
        else -> v == r || v.startsWith("$r.") || r.startsWith("$v.")
    }
}

private fun compareMcVersion(a: String, b: String): Int {
    val pa = a.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
    val pb = b.split('.', '-', '_').mapNotNull { it.toIntOrNull() }
    val max = maxOf(pa.size, pb.size)
    for (i in 0 until max) {
        val ai = pa.getOrElse(i) { 0 }
        val bi = pb.getOrElse(i) { 0 }
        if (ai != bi) return ai.compareTo(bi)
    }
    return 0
}

/** Hàm thuần kiểm tra xung đột mod trước khi launch (dựa trên tên file jar). */
internal fun shouldConfirmBeforeLaunch(jarNames: List<String>): Boolean {
    return detectConflictsFromNames(jarNames).isNotEmpty()
}

internal fun detectConflictsFromNames(jarNames: List<String>): List<SmartModPacks.ModConflict> {
    val names = jarNames.map { it.lowercase() }
    if (names.isEmpty()) return emptyList()
    val conflicts = mutableListOf<SmartModPacks.ModConflict>()

    val hasSodium = names.any { it.contains("sodium") && !it.contains("extra") && !it.contains("options") }
    val hasEmbeddium = names.any { it.contains("embeddium") }
    val hasOptifine = names.any { it.contains("optifine") || it.contains("optifabric") }
    val hasIris = names.any { it.contains("iris") }
    val hasOculus = names.any { it.contains("oculus") }
    val hasXaeroMini = names.any { it.contains("xaero") && it.contains("minimap") }
    val hasJourneyMap = names.any { it.contains("journeymap") }

    if (hasOptifine && (hasSodium || hasIris || hasEmbeddium || hasOculus)) {
        conflicts += SmartModPacks.ModConflict(
            title = "Xung đột OptiFine / OptiFabric với Sodium / Iris",
            description = "Không nên dùng chung OptiFine/OptiFabric cùng Sodium, Embeddium hoặc Iris. Hãy tắt bớt một bên."
        )
    }
    if (hasSodium && hasEmbeddium) {
        conflicts += SmartModPacks.ModConflict(
            title = "Trùng mod tối ưu Sodium và Embeddium",
            description = "Chỉ giữ Sodium (Fabric) hoặc Embeddium (Forge/NeoForge), cài cả hai sẽ gây crash."
        )
    }
    if (hasXaeroMini && hasJourneyMap) {
        conflicts += SmartModPacks.ModConflict(
            title = "Đang bật 2 mod Minimap cùng lúc",
            description = "Xaero's Minimap và JourneyMap trùng chức năng, dễ che HUD và tốn RAM."
        )
    }
    return conflicts
}

/**
 * Hệ thống tự tổng hợp mod theo mục đích (Fix lag, Sinh tồn, Đồ họa nhẹ, Tiện ích, Bản đồ, PvP)
 * và kiểm tra xung đột mod trước khi khởi chạy game.
 */
object SmartModPacks {

    enum class Category(val id: String, val label: String, val description: String) {
        FIX_LAG("fix_lag", "Fix Lag (FPS)", "Giảm giật lag, tối ưu CPU/RAM cho máy Android"),
        SURVIVAL("survival", "Sinh tồn", "Hiển thị công thức, thông tin block & tiện ích sinh tồn"),
        LIGHT_GRAPHICS("light_gfx", "Đồ họa nhẹ", "Hỗ trợ shader, bầu trời & ánh sáng mượt mà"),
        UTILITY("utility", "Tiện ích", "Phóng to, tinh chỉnh giao diện & thông số máy"),
        MAP("map", "Bản đồ", "Minimap và bản đồ thế giới trực quan"),
        PVP("pvp", "PvP", "Hỗ trợ giao tranh, hiển thị giáp/trạng thái & tối ưu góc nhìn")
    }

    data class ModSuggestion(
        val slug: String,
        val name: String,
        val summary: String,
        val category: Category,
        val supportedLoaders: Set<String>,
        val supportedMcVersions: List<String> = emptyList() // rỗng = hỗ trợ mọi phiên bản
    )

    data class ModConflict(
        val title: String,
        val description: String
    )

    val catalog: List<ModSuggestion> = listOf(
        // Fix Lag
        ModSuggestion("sodium", "Sodium", "Thay thế bộ kết xuất tăng mạnh FPS", Category.FIX_LAG, setOf("fabric", "quilt", "neoforge"), listOf("1.16+")),
        ModSuggestion("lithium", "Lithium", "Tối ưu logic tick & AI server/thế giới", Category.FIX_LAG, setOf("fabric", "quilt", "neoforge"), listOf("1.16+")),
        ModSuggestion("ferrite-core", "FerriteCore", "Giảm 30-40% mức dùng RAM", Category.FIX_LAG, setOf("fabric", "quilt", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("entityculling", "EntityCulling", "Không render mob/rương bị khuất sau tường", Category.FIX_LAG, setOf("fabric", "quilt", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("immediatelyfast", "ImmediatelyFast", "Tăng tốc vẽ HUD, chữ và entity", Category.FIX_LAG, setOf("fabric", "quilt", "forge", "neoforge"), listOf("1.18+")),
        ModSuggestion("embeddium", "Embeddium", "Bản port Sodium ổn định cho Forge/NeoForge", Category.FIX_LAG, setOf("forge", "neoforge"), listOf("1.16+")),

        // Sinh tồn
        ModSuggestion("jei", "JEI (Just Enough Items)", "Xem toàn bộ công thức chế tạo nhanh", Category.SURVIVAL, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("jade", "Jade", "Hiện tên block, máu mob & tiến độ máy khi nhìn", Category.SURVIVAL, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("appleskin", "AppleSkin", "Hiện độ no ẩn và hồi máu của thức ăn", Category.SURVIVAL, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("mouse-tweaks", "Mouse Tweaks", "Kéo thả chia đồ trong rương siêu nhanh", Category.SURVIVAL, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),

        // Đồ họa nhẹ
        ModSuggestion("iris", "Iris Shaders", "Chạy shader mượt mà cùng Sodium", Category.LIGHT_GRAPHICS, setOf("fabric", "quilt", "neoforge"), listOf("1.16+")),
        ModSuggestion("oculus", "Oculus", "Chạy shader trên Forge cùng Embeddium", Category.LIGHT_GRAPHICS, setOf("forge"), listOf("1.16+")),
        ModSuggestion("continuity", "Continuity", "Nối liền viền kính và block mượt đẹp", Category.LIGHT_GRAPHICS, setOf("fabric"), listOf("1.17+")),
        ModSuggestion("lambdynamiclights", "LambDynamicLights", "Đuốc cầm tay phát sáng quanh người chơi", Category.LIGHT_GRAPHICS, setOf("fabric", "quilt"), listOf("1.17+")),

        // Tiện ích
        ModSuggestion("modmenu", "Mod Menu", "Danh sách quản lý & cấu hình mod trong game", Category.UTILITY, setOf("fabric", "quilt"), listOf("1.16+")),
        ModSuggestion("zoomify", "Zoomify", "Phóng to tầm nhìn mượt mà bằng nút bấm", Category.UTILITY, setOf("fabric", "quilt"), listOf("1.18+")),
        ModSuggestion("cloth-config", "Cloth Config API", "Thư viện cấu hình cho nhiều mod tiện ích", Category.UTILITY, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("architectury-api", "Architectury API", "Thư viện nền bắt buộc của nhiều mod đa loader", Category.UTILITY, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),

        // Bản đồ
        ModSuggestion("xaeros-minimap", "Xaero's Minimap", "Bản đồ nhỏ góc màn hình + đánh dấu tọa độ", Category.MAP, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("xaeros-world-map", "Xaero's World Map", "Bản đồ toàn thế giới toàn màn hình", Category.MAP, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("journeymap", "JourneyMap", "Bản đồ thời gian thực nhiều tùy chọn", Category.MAP, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),

        // PvP
        ModSuggestion("fullbright-ub", "Fullbright UB", "Nhìn rõ trong hang tối (tăng gamma)", Category.PVP, setOf("fabric", "forge", "neoforge"), listOf("1.16+")),
        ModSuggestion("status-effect-bars", "Status Effect Bars", "Thanh đếm thời gian thuốc rõ ràng khi PvP", Category.PVP, setOf("fabric"), listOf("1.17+")),
        ModSuggestion("better-hurt-cam", "Better Hurt Cam", "Giảm rung màn hình khi nhận sát thương", Category.PVP, setOf("fabric", "neoforge"), listOf("1.19+"))
    )

    fun suggestionsFor(instance: Instance, category: Category? = null): List<ModSuggestion> {
        val loader = instance.loader.lowercase()
        val mc = instance.mcVersion
        return catalog.filter { item ->
            (loader in item.supportedLoaders) && (category == null || item.category == category) &&
                (item.supportedMcVersions.isEmpty() || item.supportedMcVersions.any { supportsMcVersion(it, mc) })
        }
    }

    /** Trả về các mod bị ẩn do không tương thích phiên bản MC (để UI hiện lý do). */
    fun hiddenForVersion(instance: Instance, category: Category? = null): List<ModSuggestion> {
        val loader = instance.loader.lowercase()
        val mc = instance.mcVersion
        return catalog.filter { item ->
            (loader in item.supportedLoaders) && (category == null || item.category == category) &&
                item.supportedMcVersions.isNotEmpty() && !item.supportedMcVersions.any { supportsMcVersion(it, mc) }
        }
    }

    /** Kiểm tra xung đột phổ biến giữa các tệp mod đã cài trong instance. */
    fun detectModConflicts(context: Context, instance: Instance): List<ModConflict> {
        val modsDir = NuxModManager.getTargetDir(context, instance, "mods")
        val jarNames = modsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".jar", ignoreCase = true) }
            ?.map { it.name.lowercase() }
            ?: return emptyList()

        if (jarNames.isEmpty()) return emptyList()
        val conflicts = detectConflictsFromNames(jarNames).toMutableList()

        if (instance.loader.equals("fabric", ignoreCase = true)) {
            val hasFabricApi = jarNames.any { it.contains("fabric-api") }
            if (!hasFabricApi && jarNames.size >= 2) {
                conflicts += ModConflict(
                    title = "Có thể thiếu Fabric API",
                    description = "Phần lớn mod Fabric cần Fabric API để chạy ổn định."
                )
            }
        }
        return conflicts
    }
}
