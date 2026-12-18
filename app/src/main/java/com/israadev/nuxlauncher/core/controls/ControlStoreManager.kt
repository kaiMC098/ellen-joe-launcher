package com.israadev.nuxlauncher.core.controls

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.israadev.nuxlauncher.core.controls.models.ControlShowMode
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.core.network.HttpClients
import com.israadev.nuxlauncher.core.utils.AtomicFiles
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Kho Control cộng đồng: lưu các layout chia sẻ từ cộng đồng, hỗ trợ tải về, lưu vào preset,
 * dùng trực tiếp, đánh giá 1-5 sao và chia sẻ layout bằng mã hoặc đăng lên kho cá nhân/cộng đồng.
 */
object ControlStoreManager {

    const val CAT_ALL = "all"
    const val CAT_SURVIVAL = "survival"
    const val CAT_PVP = "pvp"
    const val CAT_BUILDING = "building"
    const val CAT_REDSTONE = "redstone"
    const val CAT_MINIGAME = "minigame"

    val CATEGORIES: List<Pair<String, String>> = listOf(
        CAT_ALL to "Tất cả",
        CAT_SURVIVAL to "Sinh tồn",
        CAT_PVP to "PvP",
        CAT_BUILDING to "Xây dựng",
        CAT_REDSTONE to "Redstone",
        CAT_MINIGAME to "Mini game"
    )

    private const val REMOTE_INDEX_URL =
        "https://raw.githubusercontent.com/kaiMC098/ellen-joe-launcher/main/community-controls/index.json"
    private const val USER_STORE_FILE = "control_store_published.json"
    private const val META_FILE = "control_store_meta.json"

    private val gson = Gson()
    private val quickHttp by lazy {
        HttpClients.base.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    data class StoreEntry(
        val id: String = "",
        val name: String = "",
        val author: String = "Cộng đồng",
        val category: String = CAT_SURVIVAL,
        val description: String = "",
        val shareCode: String = "",
        val buttonCount: Int = 0,
        val ratingAvg: Float = 4.6f,
        val ratingCount: Int = 1,
        val downloads: Int = 0,
        val createdAt: Long = 0L,
        val isLocalShare: Boolean = false
    )

    data class UserMeta(
        val myRatings: MutableMap<String, Int> = mutableMapOf(),
        val extraDownloads: MutableMap<String, Int> = mutableMapOf()
    )

    fun categoryLabel(cat: String): String =
        CATEGORIES.firstOrNull { it.first == cat }?.second ?: "Khác"

    /** Nạp danh sách layout trong kho (kết hợp kho trực tuyến nếu có mạng + mẫu chuẩn + layout bạn chia sẻ). */
    suspend fun loadEntries(context: Context): List<StoreEntry> = withContext(Dispatchers.IO) {
        val dir = ControlPresetManager.dir(context)
        val meta = readMeta(dir)
        val merged = LinkedHashMap<String, StoreEntry>()

        // 1. Mẫu chuẩn cộng đồng luôn có sẵn offline
        for (item in curatedEntries()) {
            merged[item.id] = item
        }

        // 2. Kho cộng đồng online (nếu có mạng và repo có tệp index.json)
        fetchRemoteEntries().forEach { remote ->
            if (remote.id.isNotBlank() && remote.shareCode.isNotBlank()) {
                merged[remote.id] = remote
            }
        }

        // 3. Layout do người chơi tự đăng/chia sẻ trên máy
        for (local in readUserPublished(dir)) {
            merged[local.id] = local.copy(isLocalShare = true)
        }

        // Áp dụng đánh giá & lượt tải của người dùng hiện tại
        merged.values.map { applyUserMeta(it, meta) }
    }

    fun getUserRatings(context: Context): Map<String, Int> =
        readMeta(ControlPresetManager.dir(context)).myRatings.toMap()

    fun rateEntry(context: Context, entryId: String, stars: Int): StoreEntry? {
        val clamped = stars.coerceIn(1, 5)
        val dir = ControlPresetManager.dir(context)
        val meta = readMeta(dir)
        meta.myRatings[entryId] = clamped
        writeMeta(dir, meta)
        val base = (curatedEntries() + readUserPublished(dir)).firstOrNull { it.id == entryId } ?: return null
        return applyUserMeta(base, meta)
    }

    fun recordDownload(context: Context, entryId: String) {
        val dir = ControlPresetManager.dir(context)
        val meta = readMeta(dir)
        meta.extraDownloads[entryId] = (meta.extraDownloads[entryId] ?: 0) + 1
        writeMeta(dir, meta)
    }

    fun publishCurrentLayout(
        context: Context,
        name: String,
        author: String,
        category: String,
        description: String,
        buttons: List<CustomControlButton>
    ): Result<StoreEntry> {
        val cleanName = ControlPresetManager.cleanName(name)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Vui lòng nhập tên layout"))
        if (buttons.isEmpty()) return Result.failure(IllegalArgumentException("Layout chưa có nút nào"))

        val cleanAuthor = author.trim().ifBlank { "Người chơi" }.take(28)
        val cleanDesc = description.trim().ifBlank { "Layout chia sẻ từ Ellen Joe Launcher" }.take(140)
        val code = ControlLayoutIO.toShareCode(buttons)
        val entry = StoreEntry(
            id = "u_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            author = cleanAuthor,
            category = if (CATEGORIES.any { it.first == category && it.first != CAT_ALL }) category else CAT_SURVIVAL,
            description = cleanDesc,
            shareCode = code,
            buttonCount = buttons.size,
            ratingAvg = 5.0f,
            ratingCount = 1,
            downloads = 1,
            createdAt = System.currentTimeMillis(),
            isLocalShare = true
        )

        val dir = ControlPresetManager.dir(context)
        if (!dir.isDirectory) dir.mkdirs()
        val list = readUserPublished(dir).toMutableList()
        list.removeAll { it.name.equals(cleanName, ignoreCase = true) }
        list.add(0, entry)
        AtomicFiles.writeText(File(dir, USER_STORE_FILE), gson.toJson(list.take(30)))
        return Result.success(entry)
    }

    fun parseEntryButtons(entry: StoreEntry): ControlLayoutIO.ImportResult =
        ControlLayoutIO.fromShareCode(entry.shareCode)

    private fun applyUserMeta(entry: StoreEntry, meta: UserMeta): StoreEntry {
        val myStar = meta.myRatings[entry.id]
        val extraDl = meta.extraDownloads[entry.id] ?: 0
        val newCount = entry.ratingCount + if (myStar != null) 1 else 0
        val newAvg = if (myStar != null) {
            ((entry.ratingAvg * entry.ratingCount) + myStar) / newCount.coerceAtLeast(1)
        } else {
            entry.ratingAvg
        }
        return entry.copy(
            ratingAvg = newAvg,
            ratingCount = newCount,
            downloads = entry.downloads + extraDl
        )
    }

    private fun fetchRemoteEntries(): List<StoreEntry> = try {
        val req = Request.Builder().url(REMOTE_INDEX_URL).build()
        quickHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string() ?: return emptyList()
            val type = object : TypeToken<List<StoreEntry>>() {}.type
            gson.fromJson<List<StoreEntry>>(body, type) ?: emptyList()
        }
    } catch (_: Throwable) {
        emptyList()
    }

    private fun readUserPublished(dir: File): List<StoreEntry> {
        val file = File(dir, USER_STORE_FILE)
        if (!file.isFile) return emptyList()
        return try {
            val type = object : TypeToken<List<StoreEntry>>() {}.type
            gson.fromJson<List<StoreEntry>>(file.readText(), type) ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun readMeta(dir: File): UserMeta {
        val file = File(dir, META_FILE)
        if (!file.isFile) return UserMeta()
        return try {
            gson.fromJson(file.readText(), UserMeta::class.java) ?: UserMeta()
        } catch (_: Throwable) {
            UserMeta()
        }
    }

    private fun writeMeta(dir: File, meta: UserMeta) {
        try {
            if (!dir.isDirectory) dir.mkdirs()
            AtomicFiles.writeText(File(dir, META_FILE), gson.toJson(meta))
        } catch (_: Throwable) {
        }
    }

    private fun curatedEntries(): List<StoreEntry> {
        val defaults = ControlLayoutManager.getDefaultButtons()
        val builtins = ControlPresetBuiltins.all(defaults).associateBy { it.id }

        val clawPvp = (builtins[ControlPresetBuiltins.ID_PVP]?.buttons ?: defaults) + listOf(
            CustomControlButton(
                id = "claw_f5", name = "F5", keyCode = LwjglGlfwKeycode.GLFW_KEY_F5,
                xPercent = 33f, yPercent = 18f, widthDp = 44, heightDp = 38, opacity = 0.8f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            ),
            CustomControlButton(
                id = "claw_zoom", name = "ZOOM", keyCode = LwjglGlfwKeycode.GLFW_KEY_C,
                xPercent = 66f, yPercent = 22f, widthDp = 48, heightDp = 40, opacity = 0.8f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            )
        )

        val cleanSurvival = defaults.filter { it.id != "key_f5" }.map {
            it.copy(opacity = (it.opacity - 0.1f).coerceAtLeast(0.65f))
        } + listOf(
            CustomControlButton(
                id = "clean_f", name = "F", icon = "swap", keyCode = LwjglGlfwKeycode.GLFW_KEY_F,
                xPercent = 74f, yPercent = 40f, widthDp = 48, heightDp = 44, opacity = 0.78f, cornerRadiusDp = 14,
                showMode = ControlShowMode.GAME
            )
        )

        fun pack(
            id: String,
            name: String,
            author: String,
            cat: String,
            desc: String,
            buttons: List<CustomControlButton>,
            rating: Float,
            votes: Int,
            downloads: Int,
            daysAgo: Long
        ): StoreEntry = StoreEntry(
            id = id,
            name = name,
            author = author,
            category = cat,
            description = desc,
            shareCode = ControlLayoutIO.toShareCode(buttons),
            buttonCount = buttons.size,
            ratingAvg = rating,
            ratingCount = votes,
            downloads = downloads,
            createdAt = 1_760_000_000_000L - daysAgo * 86_400_000L
        )

        return listOf(
            pack(
                id = "store_survival_clean",
                name = "Sinh tồn Thoáng Màn Hình",
                author = "EllenJoe Team",
                cat = CAT_SURVIVAL,
                desc = "Nút vừa tay, độ mờ dịu mắt, có nút đổi tay F, không che tầm nhìn khi khám phá.",
                buttons = cleanSurvival,
                rating = 4.9f, votes = 128, downloads = 1840, daysAgo = 2
            ),
            pack(
                id = "store_pvp_claw",
                name = "PvP 4 Ngón (Sprint + Slot 1-2 + Zoom)",
                author = "KaitoMC",
                cat = CAT_PVP,
                desc = "Cụm Đánh / Dùng / Nhảy to dễ bấm, thêm nút Chạy, Tab, Zoom và đổi slot kiếm/block.",
                buttons = clawPvp,
                rating = 4.8f, votes = 94, downloads = 1520, daysAgo = 3
            ),
            pack(
                id = "store_pvp_2thumb",
                name = "PvP 2 Ngón Cân Bằng",
                author = "EllenJoe Team",
                cat = CAT_PVP,
                desc = "Thiết kế tối ưu cho điện thoại 2 ngón cái: nút đánh/đặt block lớn và tách rõ.",
                buttons = builtins[ControlPresetBuiltins.ID_PVP]?.buttons ?: defaults,
                rating = 4.7f, votes = 72, downloads = 980, daysAgo = 5
            ),
            pack(
                id = "store_build_pro",
                name = "Xây dựng Creative & Bay Nhanh",
                author = "BuilderVN",
                cat = CAT_BUILDING,
                desc = "Có sẵn nút Chọn Khối (chuột giữa) và Hạ độ cao tiện lợi khi xây công trình lớn.",
                buttons = builtins[ControlPresetBuiltins.ID_BUILDING]?.buttons ?: defaults,
                rating = 4.7f, votes = 51, downloads = 640, daysAgo = 7
            ),
            pack(
                id = "store_redstone_lab",
                name = "Redstone & Lệnh Nhanh",
                author = "RedstoneLab",
                cat = CAT_REDSTONE,
                desc = "Tích hợp F3 xem tọa độ/hướng block, Pick Block và phím / mở nhanh lệnh.",
                buttons = builtins[ControlPresetBuiltins.ID_REDSTONE]?.buttons ?: defaults,
                rating = 4.6f, votes = 39, downloads = 490, daysAgo = 9
            ),
            pack(
                id = "store_minigame_wasd",
                name = "Mini Game & Parkour (WASD)",
                author = "ParkourVN",
                cat = CAT_MINIGAME,
                desc = "Bỏ joystick thay bằng 4 phím WASD dứt khoát + nút Nhảy cỡ lớn để căn block chính xác.",
                buttons = builtins[ControlPresetBuiltins.ID_MINIGAME]?.buttons ?: defaults,
                rating = 4.8f, votes = 63, downloads = 870, daysAgo = 4
            )
        )
    }
}
