package com.ellenjoe.launcher.data.engine

import com.ellenjoe.launcher.data.PlayerProfile
import java.io.File
import java.util.UUID

/*
 * Ánh xạ thuần Ellen -> Zalith (không chạm Android API) để test JVM được.
 * Xem docs/ZALITH_INTEGRATION.md mục 4.3–4.5.
 */

/** Kế hoạch khởi chạy đã map xong từ [LaunchRequest]. */
data class LaunchPlan(
    val version: String,
    val loader: String,
    val internalJavaRuntime: String,
    val rendererUuid: String,
    val ramMb: Int,
    val accountName: String,
    val accountUuid: String,
    val serverAddress: String?,
    /** Phiên bản loader yêu cầu; rỗng = mới nhất tương thích (xem GameActivity). */
    val loaderVersion: String = "",
    // Phase 7: cài đặt overlay cảm ứng đã phân giải xong (không null) để engine
    // truyền sang GameActivity qua intent. Mặc định khớp AppSettings.
    val ctlSize: Int = 58,
    val ctlOpacity: Int = 100,
    val joySide: String = "left",
    val showJoystick: Boolean = true,
    val showCtlButtons: Boolean = true,
    // Phase 8: offset cụm đã chuẩn hoá/kẹp biên (-1..1, mặc định 0 = neo),
    // độ nhạy cảm ứng 1..10 (mặc định 5) và gamepad (mặc định 12%/bật rung)
    // đã phân giải xong để engine truyền qua intent như Phase 7.
    val joyOffsetX: Float = 0f,
    val joyOffsetY: Float = 0f,
    val btnOffsetX: Float = 0f,
    val btnOffsetY: Float = 0f,
    val touchSensitivity: Int = 5,
    val padDeadzone: Int = 12,
    val padVibration: Boolean = true,
    // Phase 9: JVM args theo hồ sơ (đã phân giải request/hồ sơ, rỗng = không
    // thêm) và driver đồ hoạ chi tiết đã chuẩn hoá theo id Zalith thật.
    val jvmArgs: String = "",
    val vulkanDriver: String = ZalithMappings.VULKAN_DRIVER_DEFAULT_TURNIP,
    val zinkPreferSystemDriver: Boolean = false,
    val sfpewPluginLayer: Boolean = false,
    val sfpewRelaxedContext: Boolean = false
)

/** Một ứng viên đồng bộ nội dung: file nguồn, file đích và kích thước hai phía. */
data class SyncCandidate(
    val source: File,
    val target: File,
    val sourceSize: Long,
    /** Null = đích chưa tồn tại. */
    val targetSize: Long?
)

/** Một mục đồng bộ đã được lập kế hoạch: cần chép [source] thành [target]. */
data class ContentCopy(
    val source: File,
    val target: File
)

/**
 * Ứng viên installer Forge-like rút gọn từ API Zalith (`ForgeVersions`/
 * `NeoForgeVersions`) để hàm chọn bản thuần dùng được trên JVM.
 * [versionName] null/trống = mục hỏng/không dùng được, sẽ bị bỏ qua.
 */
data class ForgeLikeCandidate(
    val versionName: String?,
    /** Forge: "installer"/"universal"/"client"; NeoForge: null (luôn là installer jar). */
    val category: String? = null,
    /** Forge: bản được đánh dấu recommended trên trang tải chính thức. */
    val recommended: Boolean = false,
    /** NeoForge: rawVersion chứa "beta" (xem `NeoForgeVersion.isBeta`). */
    val beta: Boolean = false
)

object ZalithMappings {

    // UUID renderer của Zalith (game/renderer/renderers/*.kt), xem docs mục 4.5.
    const val RENDERER_GL4ES = "8b52d82d-8f6d-4d3a-a767-dc93f8b72fc7"
    const val RENDERER_NG_GL4ES = "e7b90ed6-e518-4d4e-93dc-5c7133cd5b31"
    const val RENDERER_KOPPER_ZINK = "0fa435e2-46df-45c9-906c-b29606aaef00"
    const val RENDERER_MOBILE_GLUES = "acaf8100-bbaf-4d68-b30d-38bf42fcd640"
    const val RENDERER_VIRGL = "a3ccc1fe-de3f-4a81-8c45-2485181b63b3"
    const val RENDERER_FREEDRENO = "1ad7249f-5784-4f00-bc72-174b3578ee46"

    /**
     * Chuỗi UI kiểu "Java 21" -> tên runtime nội bộ của Zalith.
     * Không có khái niệm "Java 16" trên Android: 1.17 cần 16 vẫn chạy
     * bằng Internal-17 (docs mục 4.3/4.5). Nhãn lạ thì suy theo bản game.
     */
    fun internalJavaRuntime(uiLabel: String, version: String): String {
        val major = Regex("""(\d+)""").find(uiLabel)?.groupValues?.get(1)?.toIntOrNull()
        return when (major) {
            8 -> "Internal-8"
            11, 16, 17 -> "Internal-17"
            21, 25 -> "Internal-21"
            else -> when {
                version.startsWith("1.20.5") || version.startsWith("1.20.6") ||
                    version.startsWith("1.21") || version.startsWith("1.22") -> "Internal-21"
                version.startsWith("1.17") || version.startsWith("1.18") ||
                    version.startsWith("1.19") || version.startsWith("1.20") -> "Internal-17"
                else -> "Internal-8"
            }
        }
    }

    /** Nhãn renderer của Ellen -> UUID renderer Zalith (docs mục 4.5). */
    fun rendererUuid(uiLabel: String): String = when (uiLabel.trim()) {
        "OpenGL ES" -> RENDERER_GL4ES
        "Vulkan (Zink)" -> RENDERER_KOPPER_ZINK
        "VirGL" -> RENDERER_VIRGL
        "ANGLE" -> RENDERER_MOBILE_GLUES
        "Vulkan Native" -> RENDERER_FREEDRENO
        // Zalith không có backend CPU riêng trong nhóm renderer này; map
        // xuống VirGL (OSMesa phần mềm) như phương án chẩn đoán ở docs 4.5.
        "Phần mềm (CPU)" -> RENDERER_VIRGL
        else -> RENDERER_GL4ES
    }

    /**ramGB (số thực như 3.5) -> MB cho VersionConfig.ramAllocation, tối thiểu 256 theo engine. */
    fun ramAllocationMb(ramGB: Float): Int =
        (ramGB * 1024f).toInt().coerceAtLeast(256)

    /**
     * Tên tài khoản Minecraft hợp lệ (tối đa 16 ký tự [A-Za-z0-9_]);
     * rỗng/không hợp lệ thì dùng EllenPlayer.
     */
    fun sanitizeAccountName(raw: String): String {
        val cleaned = raw.trim()
            // Chỉ [A-Za-z0-9_]: isLetterOrDigit() của Kotlin nhận cả chữ có dấu,
            // tên đó không hợp lệ với Mojang/offline auth.
            .filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '_' }
            .take(16)
        return cleaned.ifBlank { "EllenPlayer" }
    }

    /** UUID offline chuẩn Mojang: nameUUIDFromBytes("OfflinePlayer:<tên>"). */
    fun offlineUuid(accountName: String): String =
        UUID.nameUUIDFromBytes("OfflinePlayer:$accountName".toByteArray(Charsets.UTF_8)).toString()

    fun buildPlan(request: LaunchRequest): LaunchPlan {
        val accountName = sanitizeAccountName(request.offlineName)
        return LaunchPlan(
            version = request.version.trim().ifBlank { "1.21.4" },
            loader = request.loader.trim().lowercase().ifBlank { "vanilla" },
            internalJavaRuntime = internalJavaRuntime(request.javaRuntime, request.version),
            rendererUuid = rendererUuid(request.renderer),
            ramMb = ramAllocationMb(request.ramGB),
            accountName = accountName,
            accountUuid = request.offlineUuid.trim().ifBlank { offlineUuid(accountName) },
            serverAddress = request.serverAddress?.trim()?.takeIf { it.isNotEmpty() },
            loaderVersion = request.loaderVersion.trim(),
            // Phase 7: overlay cảm ứng — giá trị tầng gọi truyền thắng; null/không
            // hợp lệ rơi về mặc định của AppSettings (engine điền giá trị đã lưu
            // vào các trường này trước khi gọi buildPlan khi tầng gọi để null).
            ctlSize = request.ctlSize?.coerceIn(24, 200) ?: 58,
            ctlOpacity = request.ctlOpacity?.coerceIn(10, 100) ?: 100,
            joySide = if (request.joySide?.trim()?.equals("right", ignoreCase = true) == true) {
                "right"
            } else {
                "left"
            },
            showJoystick = request.showJoystick ?: true,
            showCtlButtons = request.showCtlButtons ?: true,
            // Phase 8: offset/sensitivity/gamepad — null/không hợp lệ rơi về
            // mặc định khớp AppSettings (0 / 5 / 12 / true); engine điền
            // giá trị đã lưu vào request trước khi gọi hàm này.
            joyOffsetX = normalizeCtlOffset(request.joyOffsetX),
            joyOffsetY = normalizeCtlOffset(request.joyOffsetY),
            btnOffsetX = normalizeCtlOffset(request.btnOffsetX),
            btnOffsetY = normalizeCtlOffset(request.btnOffsetY),
            touchSensitivity = normalizeTouchSensitivity(request.touchSensitivity),
            padDeadzone = normalizePadDeadzone(request.padDeadzone),
            padVibration = request.padVibration ?: true,
            // Phase 9: JVM args đã được engine phân giải theo hồ sơ trước khi
            // gọi buildPlan (request trống -> hồ sơ); ở đây chỉ trim. Driver:
            // null ở request (engine chưa điền) rơi về mặc định shim Zalith.
            jvmArgs = request.jvmArgs.trim(),
            vulkanDriver = normalizeVulkanDriver(request.vulkanDriver),
            zinkPreferSystemDriver = request.zinkPreferSystemDriver ?: false,
            sfpewPluginLayer = request.sfpewPluginLayer ?: false,
            sfpewRelaxedContext = request.sfpewRelaxedContext ?: false
        )
    }

    // ------------------------------------------------------------------
    // Phase 8 wiring: vị trí cụm overlay kéo-thả + độ nhạy cảm ứng.
    // Hệ toạ độ (dùng chung cho SettingsStore, TouchPreview và GameActivity):
    // offset chuẩn hoá -1..1 theo tỉ lệ nửa khung — pixel dịch theo trục
    // ngang = offsetX × (chiều rộng khung / 2), trục dọc = offsetY ×
    // (chiều cao khung / 2). Dương: phải (X) / xuống (Y). 0 = vị trí neo
    // mặc định (joystick ở góc dưới phía joySide, cụm nút ở góc đối diện).
    // ------------------------------------------------------------------

    /** Độ nhạy cảm ứng mặc định 5 khi tầng gọi không truyền (khớp AppSettings). */
    const val DEFAULT_TOUCH_SENSITIVITY: Int = 5

    /** Deadzone gamepad mặc định 12% khi tầng gọi không truyền (khớp AppSettings). */
    const val DEFAULT_PAD_DEADZONE: Int = 12

    /** Chuẩn hoá một trục offset: null/không hữu hạn -> 0, ngoài -1..1 -> kẹp biên. */
    fun normalizeCtlOffset(value: Float?): Float =
        if (value == null || !value.isFinite()) 0f else value.coerceIn(-1f, 1f)

    /** Chuẩn hoá độ nhạy cảm ứng về 1..10; null -> mặc định 5. */
    fun normalizeTouchSensitivity(value: Int?): Int =
        (value ?: DEFAULT_TOUCH_SENSITIVITY).coerceIn(1, 10)

    /** Chuẩn hoá deadzone gamepad về 0..90 (%); null -> mặc định 12. */
    fun normalizePadDeadzone(value: Int?): Int =
        (value ?: DEFAULT_PAD_DEADZONE).coerceIn(0, 90)

    /**
     * Hệ số nhân độ dịch ngón tay khi kéo-nhìn-quanh trong game: giữ nguyên
     * công thức GameActivity đã dùng trước Phase 8
     * (`0.7 + sensitivity × 0.22`): nhạy 1 -> 0.92, mặc định 5 -> 1.8,
     * nhạy 10 -> 2.9.
     */
    fun touchLookFactor(sensitivity: Int?): Float =
        0.7f + normalizeTouchSensitivity(sensitivity) * 0.22f

    /**
     * Ngưỡng joystick ảo -> WASD: nhạy cao thì ngưỡng thấp (đẩy nhẹ là chạy).
     * Đối xứng quanh mặc định 5 để giữ đúng hành vi cũ ở mức mặc định
     * (0.35): `0.55 - sensitivity × 0.04`, kẹp 0.15..0.51
     * (nhạy 1 -> 0.51, mặc định 5 -> 0.35, nhạy 10 -> 0.15).
     */
    fun joystickWasdThreshold(sensitivity: Int?): Float =
        (0.55f - normalizeTouchSensitivity(sensitivity) * 0.04f).coerceIn(0.15f, 0.51f)

    /**
     * Kẹp offset chuẩn hoá để hộp chứa cụm (kèm lề neo) không ra khỏi khung:
     * [defaultLeftPx]/[defaultTopPx] là toạ độ góc trái-trên của hộp cụm ở
     * vị trí neo mặc định. Khung chưa đo (<= 0) thì giữ nguyên offset đã
     * chuẩn hoá; cụm rộng/cao bằng khung thì trục đó về 0.
     */
    fun clampCtlOffset(
        offsetX: Float,
        offsetY: Float,
        containerWidthPx: Float,
        containerHeightPx: Float,
        clusterWidthPx: Float,
        clusterHeightPx: Float,
        defaultLeftPx: Float,
        defaultTopPx: Float
    ): Pair<Float, Float> {
        val nx = normalizeCtlOffset(offsetX)
        val ny = normalizeCtlOffset(offsetY)
        if (containerWidthPx <= 0f || containerHeightPx <= 0f) return nx to ny
        val dx = clampDisplacement(
            rawPx = nx * containerWidthPx / 2f,
            containerPx = containerWidthPx,
            clusterPx = clusterWidthPx,
            defaultStartPx = defaultLeftPx
        )
        val dy = clampDisplacement(
            rawPx = ny * containerHeightPx / 2f,
            containerPx = containerHeightPx,
            clusterPx = clusterHeightPx,
            defaultStartPx = defaultTopPx
        )
        return (dx / (containerWidthPx / 2f)) to (dy / (containerHeightPx / 2f))
    }

    private fun clampDisplacement(
        rawPx: Float,
        containerPx: Float,
        clusterPx: Float,
        defaultStartPx: Float
    ): Float {
        if (clusterPx >= containerPx) return 0f
        val minPx = -defaultStartPx
        val maxPx = containerPx - clusterPx - defaultStartPx
        // Vị trí neo mặc định tự nó đã nằm ngoài khung (không xảy ra với neo
        // ở góc như hiện nay) thì giữ nguyên neo thay vì kẹp ngược chiều.
        if (maxPx < minPx) return 0f
        return rawPx.coerceIn(minPx, maxPx)
    }

    /**
     * Offset chuẩn hoá hiện hành cộng thêm độ dịch ngón tay vừa kéo
     * ([dragDeltaXPx]/[dragDeltaYPx]) rồi kẹp biên trong khung — dùng cho
     * thao tác kéo-cụm ở khung xem thử (Settings).
     */
    fun draggedCtlOffset(
        currentOffsetX: Float,
        currentOffsetY: Float,
        dragDeltaXPx: Float,
        dragDeltaYPx: Float,
        containerWidthPx: Float,
        containerHeightPx: Float,
        clusterWidthPx: Float,
        clusterHeightPx: Float,
        defaultLeftPx: Float,
        defaultTopPx: Float
    ): Pair<Float, Float> {
        if (containerWidthPx <= 0f || containerHeightPx <= 0f) {
            return normalizeCtlOffset(currentOffsetX) to normalizeCtlOffset(currentOffsetY)
        }
        val proposedX = normalizeCtlOffset(currentOffsetX) + dragDeltaXPx / (containerWidthPx / 2f)
        val proposedY = normalizeCtlOffset(currentOffsetY) + dragDeltaYPx / (containerHeightPx / 2f)
        return clampCtlOffset(
            proposedX, proposedY,
            containerWidthPx, containerHeightPx,
            clusterWidthPx, clusterHeightPx,
            defaultLeftPx, defaultTopPx
        )
    }

    /** Đổi offset chuẩn hoá (đã kẹp) sang pixel dịch chuyển thật theo khung. */
    fun ctlOffsetPx(
        offsetX: Float,
        offsetY: Float,
        containerWidthPx: Float,
        containerHeightPx: Float
    ): Pair<Float, Float> =
        (normalizeCtlOffset(offsetX) * containerWidthPx / 2f) to
            (normalizeCtlOffset(offsetY) * containerHeightPx / 2f)

    /**
     * Phase 7: chọn bản loader ghim hay mới nhất.
     * - [requestedLoaderVersion] (từ `LaunchRequest`) không rỗng thì dùng đúng
     *   bản đó — đường "đã ghim tại điểm gọi" thắng mọi nguồn khác.
     * - Rỗng thì dùng bản ghim trong hồ sơ ([profileLoaderVersion]) **chỉ khi**
     *   loader của yêu cầu trùng loader của hồ sơ (không ghim nhầm Fabric cho
     *   hồ sơ Forge cùng tên). Trống/không khớp -> rỗng = GameActivity lấy bản
     *   mới nhất tương thích / bản đã cài như trước.
     */
    fun resolvePinnedLoaderVersion(
        requestedLoaderVersion: String,
        profileLoaderVersion: String?,
        requestLoader: String,
        profileLoader: String?
    ): String {
        requestedLoaderVersion.trim().takeIf { it.isNotEmpty() }?.let { return it }
        val pinned = profileLoaderVersion?.trim().orEmpty()
        if (pinned.isEmpty()) return ""
        val requested = requestLoader.trim().lowercase()
        val profile = profileLoader?.trim()?.lowercase().orEmpty()
        return if (requested.isNotEmpty() && requested == profile) pinned else ""
    }

    // ------------------------------------------------------------------
    // Phase 9 wiring: JVM args + server chơi nhanh theo hồ sơ, và driver
    // đồ hoạ chi tiết theo đúng setting Zalith đã chép
    // (`setting/RendererSettings.kt`: vulkanDriver="default turnip",
    // zinkPreferSystemDriver/sfpewPluginLayer/sfpewRelaxedContext=false).
    // Đường đọc thật ở Zalith: `GameLauncher.launch` lấy
    // `version.getJvmArgs()` (VersionConfig.jvmArgs) trước, trống mới rơi
    // về `GameSettings.jvmArgs`; quick-play lấy `Version.getServerIp()`
    // (VersionConfig.serverIp) / `Version.quickPlaySingle`.
    // ------------------------------------------------------------------

    /**
     * Phase 9: phân giải JVM args cuối cùng cho lần chơi — giá trị tầng gọi
     * truyền (request) không rỗng thì thắng, trống thì lấy của hồ sơ, cả hai
     * trống -> "" = không thêm JVM args tuỳ chỉnh nào (như trước Phase 9).
     */
    fun resolveProfileJvmArgs(requestedJvmArgs: String?, profileJvmArgs: String?): String =
        requestedJvmArgs?.trim()?.takeIf { it.isNotEmpty() }
            ?: profileJvmArgs?.trim().orEmpty()

    /**
     * Phase 9: phân giải địa chỉ server chơi nhanh cuối cùng — request không
     * null/không rỗng thì thắng, còn lại lấy của hồ sơ; cả hai trống -> null
     * = vào menu chính như trước.
     */
    fun resolveProfileServerAddress(requested: String?, profileServerAddress: String?): String? =
        requested?.trim()?.takeIf { it.isNotEmpty() }
            ?: profileServerAddress?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Id driver Vulkan đóng gói sẵn của Zalith: đúng giá trị mặc định của
     * `RendererSettings.vulkanDriver` và cũng là id của driver built-in mà
     * `DriverPluginManager.initDriver` đăng ký (tên hiển thị "Turnip 24.3.4",
     * thư viện mặc định `libvulkan_freedreno.so`).
     */
    const val VULKAN_DRIVER_DEFAULT_TURNIP: String = "default turnip"

    /**
     * Một lựa chọn driver Vulkan mà UI Ellen được phép hiện. [value] là id
     * Zalith thật để lưu/truyền nguyên vẹn, không phải nhãn hiển thị.
     */
    data class VulkanDriverOption(
        val label: String,
        val value: String,
        val description: String
    )

    /**
     * Các driver Vulkan UI được hiện ở bản này. Chỉ có driver Turnip đóng
     * gói là luôn có mặt: driver ngoài (plugin FCL cài trên máy) được Zalith
     * định danh bằng tên gói APK (`DriverPluginManager.parseApkPlugin` đặt
     * `id = packageName`) và Ellen chưa liệt kê plugin ở màn Cài đặt, nên
     * không bịa thêm lựa chọn nào khác — id plugin đã lưu trước đó vẫn được
     * [normalizeVulkanDriver] giữ nguyên và UI hiện riêng một chip cho nó.
     */
    val VULKAN_DRIVER_OPTIONS: List<VulkanDriverOption> = listOf(
        VulkanDriverOption(
            label = "Turnip đóng gói trong app",
            value = VULKAN_DRIVER_DEFAULT_TURNIP,
            description = "Turnip 24.3.4 (libvulkan_freedreno.so) đi kèm APK — lựa chọn mặc định của Zalith."
        )
    )

    /**
     * Chuẩn hoá id driver về đúng dạng Zalith dùng: trống/không phải id nào
     * (kể cả chuỗi bịa kiểu "system" — Zalith không có id đó) -> driver đóng
     * gói mặc định; tên gói hợp lệ (id của plugin driver thật) giữ nguyên.
     */
    fun normalizeVulkanDriver(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty() || value.equals(VULKAN_DRIVER_DEFAULT_TURNIP, ignoreCase = true)) {
            return VULKAN_DRIVER_DEFAULT_TURNIP
        }
        val looksLikePackageName =
            Regex("""[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+""").matches(value)
        return if (looksLikePackageName) value else VULKAN_DRIVER_DEFAULT_TURNIP
    }

    /** Nhãn hiển thị cho một id driver đã chuẩn hoá. */
    fun vulkanDriverLabel(raw: String?): String {
        val normalized = normalizeVulkanDriver(raw)
        return VULKAN_DRIVER_OPTIONS.firstOrNull { it.value == normalized }?.label ?: normalized
    }

    /**
     * Renderer Ellen hiện hành có đi qua đường driver Vulkan không: chỉ hai
     * nhãn Vulkan dùng Mesa/Turnip ở Zalith (Kopper Zink cần override driver
     * Zink, Freedreno Gallium chạy trên Vulkan). Các renderer còn lại không
     * đọc `Version.getDriver()` để nạp driver ngoài nên UI làm mờ nhóm này.
     */
    fun rendererUsesVulkanDriver(rendererLabel: String): Boolean = when (rendererLabel.trim()) {
        "Vulkan (Zink)", "Vulkan Native" -> true
        else -> false
    }

    /** Chỉ Kopper Zink (`needsZinkDriverOverride`) đọc env ưu tiên driver hệ thống. */
    fun rendererUsesZinkSystemDriverPreference(rendererLabel: String): Boolean =
        rendererLabel.trim() == "Vulkan (Zink)"

    /**
     * Renderer hiện hành dùng tới SFPEW: trong nhóm renderer Ellen chọn được,
     * MobileGlues (nhãn "ANGLE") là renderer built-in khai
     * `supportsSfpewByDefault() == true` và có công tắc `sfpewLayer` riêng
     * trong cấu hình renderer; renderer plugin (không có trong danh sách UI
     * Ellen) mới đọc trực tiếp setting toàn cục `sfpewPluginLayer`.
     */
    fun rendererUsesSfpew(rendererLabel: String): Boolean =
        rendererLabel.trim() == "ANGLE"

    /**
     * Phase 7: dòng trạng thái OSD ngắn gọn từ tiến độ thật của một `Task`
     * Zalith (`progress` -1..1, `message` đã giải mã, tốc độ B/s).
     * Chỉ trình bày dữ liệu có thật: không có message thì bỏ qua, progress
     * không xác định (-1/NaN) thì không bịa phần trăm, tốc độ 0/null thì ẩn.
     */
    fun formatDownloadProgress(
        title: String,
        progress: Float,
        message: String?,
        speedBytesPerSec: Long?
    ): String {
        val parts = mutableListOf<String>()
        title.trim().takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        val text = message?.trim().orEmpty()
        if (text.isNotEmpty()) {
            parts.add(if (text.length > 110) text.take(109) + "…" else text)
        }
        if (progress.isFinite() && progress >= 0f) {
            parts.add("${(progress.coerceAtMost(1f) * 100f).toInt()}%")
        }
        val speed = speedBytesPerSec ?: 0L
        if (speed > 0L) parts.add(formatSpeedPerSec(speed))
        return parts.joinToString(" • ").ifBlank { "Đang tải…" }
    }

    private fun formatSpeedPerSec(bytesPerSec: Long): String = when {
        bytesPerSec >= 1024L * 1024L ->
            trimOneDecimal(bytesPerSec / (1024.0 * 1024.0)) + " MB/s"
        bytesPerSec >= 1024L ->
            trimOneDecimal(bytesPerSec / 1024.0) + " KB/s"
        else -> "$bytesPerSec B/s"
    }

    private fun trimOneDecimal(v: Double): String =
        String.format("%.1f", v).replace(".0", "")

    // ------------------------------------------------------------------
    // Phase 6 wiring: tài khoản Microsoft (device-code) -> Account khởi chạy.
    // Các hàm dưới đây thuần JVM (không Android API, không mạng, không DB)
    // để unit test dựng được từ response Minecraft mẫu. Token chỉ nằm trong
    // các trường của hai data class này ở RAM; toString() đã được che token
    // để lỡ ghi log cũng không lộ access/refresh token.
    // ------------------------------------------------------------------

    /** Khớp AccountType.MICROSOFT.tag / AccountType.LOCAL.tag của Zalith. */
    const val ACCOUNT_TYPE_MICROSOFT: String = "Microsoft"
    const val ACCOUNT_TYPE_LOCAL: String = "Local"

    /** Biên an toàn: token còn hạn hơn mức này mới được dùng thẳng khi chơi. */
    const val MICROSOFT_TOKEN_MIN_REMAINING_MS: Long = 60_000L

    /**
     * Ảnh chụp một tài khoản Microsoft đã lưu (Room `accounts` của Zalith),
     * điệu bộ tối thiểu để dựng Account khởi chạy. `profileId` giữ nguyên
     * dạng Minecraft API trả (32 ký tự hex không dấu gạch).
     */
    data class StoredMicrosoftAccount(
        val uniqueUUID: String = "",
        val username: String = "",
        val profileId: String = "",
        val accessToken: String = "",
        val expiresAt: Long = 0L,
        val clientToken: String = "0",
        val refreshToken: String = "",
        val xUid: String? = null,
        val skinModelTypeName: String = "NONE"
    ) {
        /** Che token: không bao giờ để chuỗi token lọt vào log/toString. */
        override fun toString(): String =
            "StoredMicrosoftAccount(username=$username, profileId=$profileId, " +
                "expiresAt=$expiresAt, hasAccessToken=${accessToken.isNotBlank() && accessToken != "0"}, " +
                "hasRefreshToken=${refreshToken.isNotBlank()})"
    }

    /** Tài khoản khởi chạy đã phân giải xong cho ZalithGameEngine. */
    data class ResolvedLaunchAccount(
        val username: String,
        val profileId: String,
        val accessToken: String,
        val clientToken: String,
        val refreshToken: String,
        val xUid: String?,
        val expiresAt: Long,
        /** [ACCOUNT_TYPE_MICROSOFT] hoặc [ACCOUNT_TYPE_LOCAL]. */
        val accountTypeTag: String
    ) {
        val isMicrosoft: Boolean get() = accountTypeTag == ACCOUNT_TYPE_MICROSOFT

        override fun toString(): String =
            "ResolvedLaunchAccount(username=$username, profileId=$profileId, " +
                "type=$accountTypeTag, expiresAt=$expiresAt)"
    }

    /** Chế độ Microsoft trong settings (kể cả chuỗi cũ "(đang đăng nhập web)"). */
    fun isMicrosoftAccountMode(accountMode: String): Boolean =
        accountMode.trim().startsWith("Microsoft", ignoreCase = true)

    /**
     * Dựng [StoredMicrosoftAccount] từ kết quả đổi token Minecraft thành công:
     * tên + profileId lấy từ PlayerProfile, hạn token tính từ expires_in.
     */
    fun microsoftAccountFromAuth(
        username: String,
        profileId: String,
        accessToken: String,
        expiresInSeconds: Int,
        nowMillis: Long,
        refreshToken: String,
        xUid: String?,
        clientToken: String,
        uniqueUUID: String = "",
        skinModelTypeName: String = "NONE"
    ): StoredMicrosoftAccount = StoredMicrosoftAccount(
        uniqueUUID = uniqueUUID.trim(),
        username = username.trim(),
        profileId = profileId.trim().replace("-", ""),
        accessToken = accessToken.trim(),
        expiresAt = if (expiresInSeconds > 0) nowMillis + expiresInSeconds * 1000L else 0L,
        clientToken = clientToken.trim().ifBlank { "0" },
        refreshToken = refreshToken.trim(),
        xUid = xUid?.trim()?.takeIf { it.isNotEmpty() },
        skinModelTypeName = skinModelTypeName.trim().ifBlank { "NONE" }
    )

    /**
     * Chọn tài khoản Microsoft đã lưu "mới nhất" (expiresAt lớn nhất) trong
     * danh sách; rỗng -> null. Chỉ lọc theo hạn ở đây, tính hợp lệ dùng
     * [usableMicrosoftAccount].
     */
    fun pickStoredMicrosoftAccount(accounts: List<StoredMicrosoftAccount>): StoredMicrosoftAccount? =
        accounts.maxByOrNull { it.expiresAt }

    /**
     * Tài khoản đã lưu dùng thẳng để chơi online được không: đúng chế độ
     * Microsoft, tên hợp lệ, profileId đúng dạng UUID Minecraft, access
     * token thật (không rỗng/"0"/"NULL") và còn hạn hơn [marginMillis].
     * Sai bất kỳ điều kiện nào -> null (tầng gọi tự làm mới bằng refresh
     * token hoặc rơi về LOCAL offline).
     */
    fun usableMicrosoftAccount(
        accountMode: String,
        stored: StoredMicrosoftAccount?,
        nowMillis: Long,
        marginMillis: Long = MICROSOFT_TOKEN_MIN_REMAINING_MS
    ): StoredMicrosoftAccount? {
        if (stored == null || !isMicrosoftAccountMode(accountMode)) return null
        val name = stored.username.trim()
        if (!Regex("""[A-Za-z0-9_]{3,16}""").matches(name)) return null
        if (!profileIdLooksValid(stored.profileId)) return null
        val token = stored.accessToken.trim()
        if (token.isEmpty() || token == "0" || token.equals("NULL", ignoreCase = true)) return null
        if (stored.expiresAt <= nowMillis + marginMillis) return null
        return stored.copy(username = name, accessToken = token)
    }

    /**
     * Phân giải tài khoản khởi chạy cuối cùng: Microsoft hợp lệ thì dùng
     * đúng token/UUID của nó (accountTypeTag = Microsoft), còn lại rơi về
     * LOCAL offline như cũ (token "0", UUID OfflinePlayer chuẩn).
     */
    fun resolveLaunchAccount(
        accountMode: String,
        stored: StoredMicrosoftAccount?,
        nowMillis: Long,
        offlineName: String,
        offlineUuid: String = "",
        marginMillis: Long = MICROSOFT_TOKEN_MIN_REMAINING_MS
    ): ResolvedLaunchAccount {
        usableMicrosoftAccount(accountMode, stored, nowMillis, marginMillis)?.let { ms ->
            return ResolvedLaunchAccount(
                username = ms.username,
                profileId = ms.profileId.trim().replace("-", ""),
                accessToken = ms.accessToken,
                clientToken = ms.clientToken.trim().ifBlank { "0" },
                refreshToken = ms.refreshToken,
                xUid = ms.xUid,
                expiresAt = ms.expiresAt,
                accountTypeTag = ACCOUNT_TYPE_MICROSOFT
            )
        }
        val name = sanitizeAccountName(offlineName)
        return ResolvedLaunchAccount(
            username = name,
            profileId = offlineUuid.trim().ifBlank { offlineUuid(name) },
            accessToken = "0",
            clientToken = "0",
            refreshToken = "0",
            xUid = null,
            expiresAt = 0L,
            accountTypeTag = ACCOUNT_TYPE_LOCAL
        )
    }

    // ------------------------------------------------------------------
    // Phase 10 wiring: nhiều tài khoản đã lưu (Microsoft + Local) và skin.
    // Snapshot chung dưới đây mang cả tag loại để hàm chọn thuần loại trừ
    // LOCAL khỏi đường Microsoft một cách tường minh; token chỉ nằm trong
    // các trường ở RAM và toString() đã che token như StoredMicrosoftAccount.
    // ------------------------------------------------------------------

    /**
     * Ảnh chụp một hàng trong Room `accounts` của Zalith (Microsoft, Local
     * hoặc loại khác nếu có). Dùng cho việc chọn tài khoản khởi chạy ở engine
     * và cho settings `microsoftProfileId`/`localUniqueUUID` ở AppController.
     */
    data class StoredAccountSnapshot(
        val uniqueUUID: String = "",
        val username: String = "",
        val profileId: String = "",
        val accountTypeTag: String = "",
        val expiresAt: Long = 0L,
        val accessToken: String = "",
        val clientToken: String = "0",
        val refreshToken: String = "",
        val xUid: String? = null,
        val skinModelTypeName: String = "NONE"
    ) {
        val isMicrosoft: Boolean
            get() = accountTypeTag.trim().equals(ACCOUNT_TYPE_MICROSOFT, ignoreCase = true)

        val isLocal: Boolean
            get() = accountTypeTag.trim().equals(ACCOUNT_TYPE_LOCAL, ignoreCase = true)

        /** Che token: không bao giờ để chuỗi token lọt vào log/toString. */
        override fun toString(): String =
            "StoredAccountSnapshot(username=$username, profileId=$profileId, " +
                "type=$accountTypeTag, expiresAt=$expiresAt, " +
                "hasAccessToken=${accessToken.isNotBlank() && accessToken != "0"}, " +
                "hasRefreshToken=${refreshToken.isNotBlank()})"
    }

    /** Chuyển snapshot chung sang dạng Microsoft thuần để dùng lại [usableMicrosoftAccount]. */
    fun snapshotToStoredMicrosoftAccount(snap: StoredAccountSnapshot): StoredMicrosoftAccount =
        StoredMicrosoftAccount(
            uniqueUUID = snap.uniqueUUID,
            username = snap.username,
            profileId = snap.profileId,
            accessToken = snap.accessToken,
            expiresAt = snap.expiresAt,
            clientToken = snap.clientToken,
            refreshToken = snap.refreshToken,
            xUid = snap.xUid,
            skinModelTypeName = snap.skinModelTypeName
        )

    /** Gắn tag loại cho một snapshot Microsoft sẵn có (mặc định đúng loại Microsoft). */
    fun storedMicrosoftToSnapshot(
        ms: StoredMicrosoftAccount,
        accountTypeTag: String = ACCOUNT_TYPE_MICROSOFT
    ): StoredAccountSnapshot = StoredAccountSnapshot(
        uniqueUUID = ms.uniqueUUID,
        username = ms.username,
        profileId = ms.profileId,
        accountTypeTag = accountTypeTag,
        expiresAt = ms.expiresAt,
        accessToken = ms.accessToken,
        clientToken = ms.clientToken,
        refreshToken = ms.refreshToken,
        xUid = ms.xUid,
        skinModelTypeName = ms.skinModelTypeName
    )

    /**
     * Chuẩn hoá profileId để so khớp/lưu settings: bỏ khoảng trắng, dấu
     * ngoặc bao ngoài và dấu gạch ngang, viết thường. Rỗng -> "".
     */
    fun normalizeProfileId(raw: String?): String =
        raw?.trim()?.removePrefix("{")?.removeSuffix("}")?.replace("-", "")?.lowercase().orEmpty()

    /** Hai profileId khớp nhau sau chuẩn hoá (rỗng không bao giờ khớp). */
    fun profileIdsMatch(a: String?, b: String?): Boolean {
        val left = normalizeProfileId(a)
        return left.isNotEmpty() && left == normalizeProfileId(b)
    }

    /**
     * Phase 10: chọn tài khoản Microsoft dùng thẳng khi chơi trong danh sách
     * snapshot đã lưu, theo thứ tự:
     * 1. Người dùng đã chọn qua [desiredProfileId] mà còn dùng thẳng được.
     * 2. Không có người khớp còn dùng được -> tài khoản mới nhất còn hạn
     *    (`expiresAt` lớn nhất trong các tài khoản dùng thẳng được).
     * 3. Không tài khoản Microsoft nào còn dùng thẳng được -> null; tầng gọi
     *    tự thử refresh bằng [pickMicrosoftRefreshCandidate] hoặc rơi về
     *    LOCAL như Phase 6.
     *
     * Chỉ xét snapshot đúng tag Microsoft: LOCAL (và loại khác) không bao giờ
     * bị chọn nhầm làm Microsoft dù có profileId/token trông giống. Điều kiện
     * "dùng thẳng được" đúng hệt [usableMicrosoftAccount] ở chế độ Microsoft.
     */
    fun pickPreferredMicrosoftAccount(
        accounts: List<StoredAccountSnapshot>,
        desiredProfileId: String?,
        nowMillis: Long,
        marginMillis: Long = MICROSOFT_TOKEN_MIN_REMAINING_MS
    ): StoredAccountSnapshot? {
        val usable = accounts.filter { it.isMicrosoft }
            .filter { snap ->
                usableMicrosoftAccount(
                    ACCOUNT_TYPE_MICROSOFT, snapshotToStoredMicrosoftAccount(snap), nowMillis, marginMillis
                ) != null
            }
        if (usable.isEmpty()) return null
        val desired = desiredProfileId?.trim().orEmpty()
        if (desired.isNotEmpty()) {
            usable.firstOrNull { profileIdsMatch(it.profileId, desired) }?.let { return it }
        }
        return usable.maxByOrNull { it.expiresAt }
    }

    /**
     * Ứng viên để thử làm mới refresh token khi không có tài khoản Microsoft
     * nào dùng thẳng được: đúng người dùng đã chọn (kể cả đã hết hạn) trước,
     * không có/không khớp thì Microsoft mới nhất theo `expiresAt`. Không có
     * tài khoản Microsoft nào -> null. Hàm này không tự kiểm tra refresh
     * token — tầng gọi (engine) tự quyết xem refresh token có dùng được không.
     */
    fun pickMicrosoftRefreshCandidate(
        accounts: List<StoredAccountSnapshot>,
        desiredProfileId: String?
    ): StoredAccountSnapshot? {
        val microsoft = accounts.filter { it.isMicrosoft }
        if (microsoft.isEmpty()) return null
        val desired = desiredProfileId?.trim().orEmpty()
        if (desired.isNotEmpty()) {
            microsoft.firstOrNull { profileIdsMatch(it.profileId, desired) }?.let { return it }
        }
        return microsoft.maxByOrNull { it.expiresAt }
    }

    /**
     * Tài khoản Local đã lưu đang dùng cho lần chơi offline: ưu tiên khớp
     * `uniqueUUID` đã lưu trong settings, không có/không khớp thì khớp theo
     * tên người chơi (không phân biệt hoa thường). Không có Local nào khớp
     * -> null để tầng gọi rơi về tài khoản offline tạm như trước Phase 10.
     * Tài khoản Microsoft không bao giờ được trả về ở đây.
     */
    fun pickActiveLocalAccount(
        accounts: List<StoredAccountSnapshot>,
        desiredUniqueUUID: String?,
        username: String?
    ): StoredAccountSnapshot? {
        val locals = accounts.filter { it.isLocal }
        if (locals.isEmpty()) return null
        val desired = desiredUniqueUUID?.trim().orEmpty()
        if (desired.isNotEmpty()) {
            locals.firstOrNull { it.uniqueUUID.trim() == desired }?.let { return it }
        }
        val name = username?.trim().orEmpty()
        if (name.isEmpty()) return null
        return locals.firstOrNull { it.username.trim().equals(name, ignoreCase = true) }
    }

    // ------------------------------------------------------------------
    // Phase 10: kiểm tra ảnh skin thuần (kích thước file + kích thước ảnh).
    // Quy ước kích thước đúng LocalSkinUtils của Zalith đã chép:
    // validateSkinFile chỉ nhận 64x64 (DualLayer) hoặc 64x32 (Classic).
    // ------------------------------------------------------------------

    /** Giới hạn cứng khi nhập skin từ thiết bị: file quá lớn hơn mức này bị từ chối. */
    const val MAX_SKIN_FILE_BYTES: Long = 2L * 1024L * 1024L

    /** Lý do một file ảnh không dùng được làm skin Minecraft. */
    enum class SkinImageProblem {
        /** File lớn hơn [MAX_SKIN_FILE_BYTES]. */
        TOO_LARGE,

        /** Không đọc được kích thước ảnh (file hỏng/không phải ảnh/đọc bounds thất bại). */
        UNREADABLE,

        /** Đọc được ảnh nhưng không đúng 64x64 hoặc 64x32. */
        UNSUPPORTED_SIZE
    }

    /**
     * Phân loại một file ảnh skin từ dung lượng + kích thước đã đọc bằng
     * BitmapFactory bounds: null = dùng được. Thứ tự ưu tiên: quá lớn trước,
     * rồi không đọc được, rồi sai kích thước chuẩn Minecraft.
     */
    fun skinImageProblem(fileSizeBytes: Long, width: Int, height: Int): SkinImageProblem? = when {
        fileSizeBytes > MAX_SKIN_FILE_BYTES -> SkinImageProblem.TOO_LARGE
        fileSizeBytes < 0L || width <= 0 || height <= 0 -> SkinImageProblem.UNREADABLE
        (width == 64 && height == 64) || (width == 64 && height == 32) -> null
        else -> SkinImageProblem.UNSUPPORTED_SIZE
    }

    /** Vùng chữ nhật trong ảnh skin (toạ độ pixel gốc của file). */
    data class SkinCropRect(val x: Int, val y: Int, val width: Int, val height: Int)

    /**
     * Vùng mặt trước của skin chuẩn: đầu nằm ở (8, 8) kích thước 8x8 trong cả
     * bản 64x64 lẫn 64x32. Kích thước không phải skin chuẩn -> null.
     */
    fun skinFaceCrop(width: Int, height: Int): SkinCropRect? =
        if ((width == 64 && height == 64) || (width == 64 && height == 32)) {
            SkinCropRect(x = 8, y = 8, width = 8, height = 8)
        } else {
            null
        }

    private fun profileIdLooksValid(profileId: String): Boolean {
        val raw = profileId.trim()
        return Regex("""[0-9a-fA-F]{32}""").matches(raw) ||
            Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}""").matches(raw)
    }

    /**
     * Tên thư mục/id phiên bản loader theo đúng quy ước của Zalith
     * (`GameInstaller.createPathConfig` + regex trong `VersionInfoUtils`):
     * fabric -> `fabric-loader-<ver>-<mc>`, quilt -> `quilt-loader-<ver>-<mc>`.
     * Forge/NeoForge đi đường riêng ở Phase 5 — đã đối chiếu mã gốc
     * (`GameInstaller` dòng `forgeDir`/`neoforgeDir`): quy ước thật là
     * forge -> `forge-<versionName>`, neoforge -> `neoforge-<versionName>`
     * (KHÔNG có hậu tố `-<mc>` như fabric-loader; số build Forge tự nó đã
     * đặc trưng cho một bản MC nên không cần hậu tố). Loader khác
     * (vanilla/...) trả null vì không đi đường này.
     */
    fun loaderVersionDirName(loader: String, loaderVersion: String, mcVersion: String): String? {
        val version = loaderVersion.trim()
        val mc = mcVersion.trim()
        if (version.isEmpty() || mc.isEmpty()) return null
        return when (loader.trim().lowercase()) {
            "fabric" -> "fabric-loader-$version-$mc"
            "quilt" -> "quilt-loader-$version-$mc"
            "forge" -> "forge-$version"
            "neoforge" -> "neoforge-$version"
            else -> null
        }
    }

    /**
     * Đảo ngược [loaderVersionDirName] cho forge/neoforge: tách số phiên bản
     * ra khỏi tên thư mục loader đã cài (`forge-47.2.0` -> `47.2.0`).
     * Tên không đúng tiền tố hoặc phần phiên bản trống -> null.
     */
    fun forgeLikeDirNameVersion(loader: String, dirName: String): String? {
        val prefix = when (loader.trim().lowercase()) {
            "forge" -> "forge-"
            "neoforge" -> "neoforge-"
            else -> return null
        }
        if (!dirName.startsWith(prefix)) return null
        return dirName.removePrefix(prefix).trim().takeIf { it.isNotEmpty() }
    }

    /**
     * Chuẩn hoá phiên bản Forge do người dùng ghim (đường dự phòng khi không
     * dựng được từ đối tượng API): trả cặp (versionName, inherit).
     * Theo `GameInstaller.createForgeLikeTask`: versionName dạng
     * `1.19.3-41.2.8` thì inherit là phần trước dấu gạch, versionName là phần
     * sau; còn lại giữ nguyên (versionName = bản ghim, inherit = [mcVersion]).
     */
    fun normalizeForgePinnedVersion(mcVersion: String, pinned: String): Pair<String, String> {
        val value = pinned.trim()
        val mc = mcVersion.trim()
        return if (value.startsWith("1.") && value.contains("-")) {
            value.substringAfter("-") to value.substringBefore("-")
        } else {
            value to mc
        }
    }

    /**
     * Dựng rawVersion + cờ legacy cho `NeoForgeVersion` từ versionName đã lưu
     * khi phải tự tạo đối tượng (API không gọi được): NeoForge bản 1.20.1 có
     * rawVersion dạng `1.20.1-47.1.99` còn versionName đã bị Zalith rút còn
     * `47.1.99` (`NeoForgeVersion.parseVersionName`). Các bản hiện đại giữ
     * nguyên versionName làm rawVersion (`21.1.77`, kể cả hậu tố `-beta`).
     */
    fun neoForgeRawVersion(mcVersion: String, versionName: String): Pair<String, Boolean> {
        val mc = mcVersion.trim()
        val value = versionName.trim()
        return if (mc == "1.20.1") {
            val raw = if (value.startsWith("1.20.1-")) value else "1.20.1-$value"
            raw to true
        } else {
            value to false
        }
    }

    /**
     * Bản MC dùng để cài Forge (processedInherit) theo đúng logic
     * `GameInstaller.createForgeLikeTask`: chỉ Forge (không phải NeoForge)
     * có versionName dạng `<mc>-<số build>` mới tách inherit từ versionName;
     * còn lại dùng inherit của đối tượng loader.
     */
    fun processedForgeInherit(isNeoForge: Boolean, inherit: String, versionName: String): String {
        val value = versionName.trim()
        return if (!isNeoForge && value.startsWith("1.") && value.contains("-")) {
            value.substringBefore("-")
        } else {
            inherit.trim()
        }
    }

    /**
     * Chọn installer Forge "mới nhất tương thích" từ danh sách API (đã sắp
     * giảm dần theo số build ở `ForgeVersions.fetchForgeList`): bỏ mục
     * null/trống versionName; ưu tiên installer jar + recommended, rồi
     * installer jar, rồi bản recommended bất kỳ, cuối cùng bản đầu tiên.
     * Danh sách rỗng/toàn mục hỏng -> null (người gọi rơi xuống bản đã cài).
     */
    fun pickLatestForgeInstallerVersion(candidates: List<ForgeLikeCandidate?>): String? {
        val valid = candidates.filterNotNull()
            .filter { !it.versionName.isNullOrBlank() }
        val installers = valid.filter { it.category.equals("installer", ignoreCase = true) }
        return (installers.firstOrNull { it.recommended }
            ?: installers.firstOrNull()
            ?: valid.firstOrNull { it.recommended }
            ?: valid.firstOrNull())?.versionName?.trim()
    }

    /**
     * Chọn NeoForge "mới nhất tương thích" từ danh sách API (đã sắp giảm dần
     * theo số build ở `NeoForgeVersions.fetchNeoForgeList`): bỏ mục null/
     * trống; bỏ qua bản beta (cờ [ForgeLikeCandidate.beta] hoặc tên chứa
     * "beta") khi còn bản thường; toàn beta thì lấy bản đầu tiên.
     * Danh sách rỗng/toàn mục hỏng -> null.
     */
    fun pickLatestNeoForgeInstallerVersion(candidates: List<ForgeLikeCandidate?>): String? {
        val valid = candidates.filterNotNull()
            .filter { !it.versionName.isNullOrBlank() }
        fun isBeta(candidate: ForgeLikeCandidate): Boolean =
            candidate.beta || candidate.versionName!!.contains("beta", ignoreCase = true)
        return (valid.firstOrNull { !isBeta(it) } ?: valid.firstOrNull())
            ?.versionName?.trim()
    }

    /**
     * Nhận diện "thư viện chính của loader có mặt trong danh sách libraries":
     * forge -> `net.minecraftforge:forge:`/`net.minecraftforge:fmlloader:`;
     * neoforge -> `net.neoforged:neoforge:`/`net.neoforged:forge:`/
     * `net.neoforged.fancymodloader:loader:` (khớp các artifact mà
     * `VersionInfoUtils.detectModLoaders` dùng để nhận diện loader).
     */
    fun forgeLikeLibraryPresent(loader: String, libraryNames: List<String>): Boolean {
        val markers = when (loader.trim().lowercase()) {
            "forge" -> listOf("net.minecraftforge:forge:", "net.minecraftforge:fmlloader:")
            "neoforge" -> listOf(
                "net.neoforged:neoforge:",
                "net.neoforged:forge:",
                "net.neoforged.fancymodloader:loader:"
            )
            else -> return false
        }
        return libraryNames.any { name -> markers.any { name.startsWith(it) } }
    }

    /**
     * Nhận diện bản Forge/NeoForge đã cài+merge xong (trạng thái cuối của
     * `GameInstaller.createGameInstalledTask`): id JSON khớp tên thư mục,
     * không còn `inheritsFrom`, thông tin LaunchFor ghi đúng bản Minecraft,
     * và libraries chứa thư viện chính của loader. Thiếu bất kỳ điều kiện
     * nào (vd JSON của installer chưa merge còn inheritsFrom) -> false để
     * cài lại từ đầu.
     */
    fun isMergedForgeLikeVersion(
        loader: String,
        mcVersion: String,
        expectedId: String,
        jsonId: String?,
        inheritsFrom: String?,
        launchForMinecraftVersion: String?,
        libraryNames: List<String>
    ): Boolean {
        val expected = expectedId.trim()
        if (expected.isEmpty() || jsonId != expected) return false
        if (!inheritsFrom.isNullOrBlank()) return false
        if (launchForMinecraftVersion != mcVersion.trim()) return false
        return forgeLikeLibraryPresent(loader, libraryNames)
    }

    /**
     * Chọn bản Fabric "mới nhất tương thích" từ danh sách API trả về:
     * ưu tiên bản ổn định đầu tiên, không có bản ổn định thì lấy bản đầu tiên.
     */
    fun pickLatestFabricVersion(candidates: List<Pair<String, Boolean>>): String? =
        candidates.firstOrNull { (_, stable) -> stable }?.first
            ?: candidates.firstOrNull()?.first

    /**
     * Chọn bản Quilt mới nhất từ danh sách API trả về: bản đầu tiên không chứa
     * "beta". Không dùng cờ `stable` của `QuiltVersion` vì bản chép hiện tại
     * đặt `stable = version.contains("beta")` (ngược trực giác) — xem docs Phase 4.
     */
    fun pickLatestQuiltVersion(versions: List<String>): String? =
        versions.firstOrNull { !it.contains("beta", ignoreCase = true) }
            ?: versions.firstOrNull()

    // ------------------------------------------------------------------
    // Phase 14 wiring: cách ly thư mục game theo từng hồ sơ (mặc định tắt).
    // Hồ sơ không isolated dùng nguyên filesDir như trước Phase 14. Hồ sơ
    // isolated dùng thư mục riêng `instances/<tên đã chuẩn hoá>/` làm
    // gameHome: engine nạp version từ đó, GameActivity đồng bộ mod/pack/
    // shader từ gốc vào đó (isolationType của Zalith theo thư mục phiên bản
    // vẫn tắt — đây là cách ly ở mức gameHome, không phải mức version).
    // Hàm dưới đây thuần (chỉ dựng đường dẫn/đọc trạng thái file khi lập
    // kế hoạch đồng bộ), việc tạo thư mục do engine/AppController làm khi
    // dùng. Đổi tên hồ sơ sẽ trỏ sang thư mục instance khác theo tên mới;
    // thư mục cũ vẫn nằm trên đĩa, không bị xoá.
    // ------------------------------------------------------------------

    /** Thư mục chứa mọi instance cách ly, nằm trực tiếp trong filesDir. */
    const val INSTANCES_DIR_NAME: String = "instances"

    /** Tên instance mặc định khi tên hồ sơ chuẩn hoá thành rỗng. */
    const val DEFAULT_INSTANCE_DIR_NAME: String = "profile"

    /** Giới hạn độ dài tên thư mục instance đã chuẩn hoá. */
    const val MAX_INSTANCE_DIR_NAME_LENGTH: Int = 64

    /**
     * Chuẩn hoá tên hồ sơ thành một tên thư mục instance an toàn: giữ chữ
     * số/chữ cái (kể cả chữ có dấu), `_` và `-`; mọi ký tự còn lại (khoảng
     * trắng, `/`, `\`, `:`, `*`, `?`, `"`, `<`, `>`, `|`, control...) thành
     * `_`. Dấu `.` cũng thành `_` nên kết quả không bao giờ là `.`/`..` hay
     * chứa phân tách đường dẫn. Cắt `_` thừa ở hai đầu, giới hạn 64 ký tự;
     * rỗng (kể cả tên toàn ký tự cấm) -> [DEFAULT_INSTANCE_DIR_NAME].
     */
    fun sanitizeInstanceDirName(name: String): String {
        val cleaned = buildString(name.length) {
            for (ch in name.trim()) {
                append(if (ch.isLetterOrDigit() || ch == '_' || ch == '-') ch else '_')
            }
        }
        val trimmed = cleaned.trim('_', '.', ' ').take(MAX_INSTANCE_DIR_NAME_LENGTH).trimEnd('_', '.', ' ')
        return trimmed.ifBlank { DEFAULT_INSTANCE_DIR_NAME }
    }

    /**
     * Thư mục game (gameHome) cho một hồ sơ: không isolated -> [filesDir]
     * nguyên vẹn như trước Phase 14; isolated ->
     * `File(filesDir, "instances/<tên đã chuẩn hoá>")`. Hàm thuần chỉ dựng
     * đường dẫn (không tạo thư mục) để unit test JVM dùng được; engine và
     * AppController tạo thư mục khi dùng thật.
     */
    fun resolveGameHome(filesDir: File, profile: PlayerProfile): File =
        if (!profile.isolated) {
            filesDir
        } else {
            File(File(filesDir, INSTANCES_DIR_NAME), sanitizeInstanceDirName(profile.name))
        }

    /**
     * Hàm thuần lập kế hoạch đồng bộ nội dung (chỉ dựa trên danh sách ứng viên
     * + kích thước, không đọc/ghi file): chép khi đích chưa có hoặc khác kích
     * thước nguồn; không chép file `.part` đang tải dở; không chép khi nguồn
     * và đích là cùng một file vật lý (hồ sơ không isolated thì instance
     * chính là filesDir nên mọi mục đều tự bỏ qua; hồ sơ isolated thì đích
     * là `instances/<tên>/` khác nguồn nên kế hoạch liệt kê file cần chép).
     */
    fun planContentCopies(candidates: List<SyncCandidate>): List<ContentCopy> =
        candidates.filter { candidate ->
            !candidate.source.name.endsWith(".part", ignoreCase = true) &&
                !isSamePath(candidate.source, candidate.target) &&
                (candidate.targetSize == null || candidate.targetSize != candidate.sourceSize)
        }.map { ContentCopy(source = it.source, target = it.target) }

    /**
     * Lập kế hoạch đồng bộ nội dung Ellen đã tải thật vào thư mục instance:
     * các file jar trong `<sourceRoot>/mods`, mọi mục trong
     * `<sourceRoot>/resourcepacks` và `<sourceRoot>/shaderpacks` (file hoặc thư
     * mục pack) sang
     * các thư mục cùng tên trong [instanceDir]. Chỉ liệt kê tầng trên cùng.
     * Kích thước thư mục = tổng kích thước đệ quy. Hàm chỉ đọc trạng thái file
     * (không chép) để unit test JVM dùng thư mục tạm được.
     *
     * Phase 14: khi hồ sơ isolated, [instanceDir] là
     * `instances/<tên>/` khác [sourceRoot] (filesDir) nên kế hoạch này đưa
     * mod/resourcepack/shader (file còn bật) từ thư mục gốc vào instance
     * trước khi chơi; file `.disabled`/`.part` bị bỏ qua như Phase 9. Đây
     * là chép (không phải di chuyển): bản ở thư mục gốc giữ nguyên.
     */
    fun planInstanceContentSync(sourceRoot: File, instanceDir: File): List<ContentCopy> {
        val candidates = mutableListOf<SyncCandidate>()

        fun collect(subDir: String, accept: (File) -> Boolean) {
            val sourceDir = File(sourceRoot, subDir)
            sourceDir.listFiles()?.forEach { source ->
                if (!accept(source)) return@forEach
                val target = File(File(instanceDir, subDir), source.name)
                candidates += SyncCandidate(
                    source = source,
                    target = target,
                    sourceSize = sizeOfEntry(source),
                    targetSize = if (target.exists()) sizeOfEntry(target) else null
                )
            }
        }

        collect("mods") { it.isFile && it.extension.equals("jar", ignoreCase = true) }
        // Phase 9: file đã tắt (`.zip.disabled`) không được đồng bộ vào
        // instance — trước đây collect nhận mọi mục nên pack tắt vẫn bị chép
        // chép sang. Mod tắt tự bị loại vì đuôi thực của chúng là `.disabled`.
        collect("resourcepacks") {
            (it.isFile || it.isDirectory) && !it.name.endsWith(".disabled", ignoreCase = true)
        }
        collect("shaderpacks") {
            (it.isFile || it.isDirectory) && !it.name.endsWith(".disabled", ignoreCase = true)
        }

        return planContentCopies(candidates)
    }

    private fun isSamePath(a: File, b: File): Boolean =
        runCatching { a.canonicalFile == b.canonicalFile }
            .getOrDefault(a.absoluteFile == b.absoluteFile)

    private fun sizeOfEntry(file: File): Long =
        if (file.isDirectory) {
            file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else {
            file.length()
        }
}
