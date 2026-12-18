package com.israadev.nuxlauncher.core.controls

import com.israadev.nuxlauncher.core.controls.models.ControlShowMode
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode

/**
 * Preset bawaan Amber. Dibuat dari layout bawaan ([defaults]) supaya tombol sistemnya (FPS, keyboard, menu) dan
 * tombol aksinya tetap sama; yang berbeda hanya cara bergerak:
 * - Standar: layout bawaan apa adanya (joystick).
 * - WASD tanpa analog: joystick diganti empat tombol W, A, S, D, ditambah tombol lari (Ctrl).
 * - Panah tanpa analog: sama, tetapi memakai tombol panah (untuk pemain yang mengatur gerak game ke tombol panah).
 *
 * Preset bawaan hanya disalin sekali ke daftar preset ([ControlPresetManager.ensureBuiltins]) sebagai preset biasa,
 * jadi bisa diubah namanya, dan dihapus kalau mengganggu. Murni logika (tanpa Android) supaya mudah diuji.
 */
object ControlPresetBuiltins {
    const val ID_STANDARD = "p_bawaanstandar"
    const val ID_WASD = "p_bawaanwasd"
    const val ID_ARROWS = "p_bawaanpanah"
    const val ID_SURVIVAL = "p_sinh_ton"
    const val ID_PVP = "p_pvp"
    const val ID_BUILDING = "p_xay_dung"
    const val ID_REDSTONE = "p_redstone"
    const val ID_MINIGAME = "p_minigame"

    val IDS: List<String> = listOf(
        ID_STANDARD, ID_WASD, ID_ARROWS,
        ID_SURVIVAL, ID_PVP, ID_BUILDING, ID_REDSTONE, ID_MINIGAME
    )

    /**
     * @param order dipakai sebagai waktu simpan: angka kecil supaya preset bawaan selalu berada di bawah preset
     * buatan pengguna (daftar diurutkan dari waktu simpan terbaru), dengan urutan tetap di antara mereka.
     */
    class Builtin(val id: String, val name: String, val order: Long, val buttons: List<CustomControlButton>)

    fun all(defaults: List<CustomControlButton>): List<Builtin> = listOf(
        Builtin(ID_STANDARD, "Tiêu chuẩn (Joystick)", 8, defaults),
        Builtin(ID_SURVIVAL, "Sinh tồn (Gọn màn hình)", 7, survivalLayout(defaults)),
        Builtin(ID_PVP, "PvP (Nhanh tay + Sprint/Zoom)", 6, pvpLayout(defaults)),
        Builtin(ID_BUILDING, "Xây dựng (Bay + Đặt khối nhanh)", 5, buildingLayout(defaults)),
        Builtin(ID_REDSTONE, "Redstone (F3 + Pick Block)", 4, redstoneLayout(defaults)),
        Builtin(ID_MINIGAME, "Mini game (WASD + Nhảy to)", 3, minigameLayout(defaults)),
        Builtin(
            ID_WASD, "WASD (Không Analog)", 2,
            withoutAnalog(
                defaults,
                labels = listOf("W", "A", "S", "D"),
                keys = listOf(
                    LwjglGlfwKeycode.GLFW_KEY_W, LwjglGlfwKeycode.GLFW_KEY_A,
                    LwjglGlfwKeycode.GLFW_KEY_S, LwjglGlfwKeycode.GLFW_KEY_D
                )
            )
        ),
        Builtin(
            ID_ARROWS, "Mũi tên (Không Analog)", 1,
            withoutAnalog(
                defaults,
                labels = listOf("\u2191", "\u2190", "\u2193", "\u2192"),
                keys = listOf(
                    LwjglGlfwKeycode.GLFW_KEY_UP, LwjglGlfwKeycode.GLFW_KEY_LEFT,
                    LwjglGlfwKeycode.GLFW_KEY_DOWN, LwjglGlfwKeycode.GLFW_KEY_RIGHT
                )
            )
        )
    )

    private fun survivalLayout(defaults: List<CustomControlButton>): List<CustomControlButton> {
        val extras = listOf(
            CustomControlButton(
                id = "surv_offhand", name = "ĐỔI TAY (F)", keyCode = LwjglGlfwKeycode.GLFW_KEY_F,
                xPercent = 72f, yPercent = 40f, widthDp = 48, heightDp = 44, opacity = 0.85f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            ),
            CustomControlButton(
                id = "surv_drop", name = "VỨT (Q)", keyCode = LwjglGlfwKeycode.GLFW_KEY_Q,
                xPercent = 72f, yPercent = 25f, widthDp = 48, heightDp = 40, opacity = 0.80f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            )
        )
        return defaults + extras
    }

    private fun pvpLayout(defaults: List<CustomControlButton>): List<CustomControlButton> {
        val enlarged = defaults.map { b ->
            when (b.id) {
                "mouse_attack", "mouse_use", "key_jump" -> b.copy(
                    widthDp = (b.widthDp + 10).coerceAtMost(92),
                    heightDp = (b.heightDp + 10).coerceAtMost(92),
                    opacity = 0.90f
                )
                else -> b
            }
        }
        val extras = listOf(
            CustomControlButton(
                id = "pvp_sprint", name = "CHẠY", keyCode = LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, isToggle = true,
                xPercent = 26f, yPercent = 56f, widthDp = 54, heightDp = 48, opacity = 0.9f, cornerRadiusDp = 24,
                showMode = ControlShowMode.GAME
            ),
            CustomControlButton(
                id = "pvp_tab", name = "TAB", keyCode = LwjglGlfwKeycode.GLFW_KEY_TAB,
                xPercent = 66f, yPercent = 10f, widthDp = 52, heightDp = 36, opacity = 0.82f, cornerRadiusDp = 10,
                showMode = ControlShowMode.GAME
            ),
            CustomControlButton(
                id = "pvp_slot1", name = "1", keyCode = LwjglGlfwKeycode.GLFW_KEY_1,
                xPercent = 74f, yPercent = 36f, widthDp = 44, heightDp = 44, opacity = 0.85f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            ),
            CustomControlButton(
                id = "pvp_slot2", name = "2", keyCode = LwjglGlfwKeycode.GLFW_KEY_2,
                xPercent = 83f, yPercent = 36f, widthDp = 44, heightDp = 44, opacity = 0.85f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            )
        )
        return enlarged + extras
    }

    private fun buildingLayout(defaults: List<CustomControlButton>): List<CustomControlButton> {
        val extras = listOf(
            CustomControlButton(
                id = "bld_pick", name = "LẤY KHỐI", isMouseButton = true, mouseButton = 2,
                xPercent = 72f, yPercent = 38f, widthDp = 58, heightDp = 44, opacity = 0.88f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            ),
            CustomControlButton(
                id = "bld_flydown", name = "XUỐNG", keyCode = LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT,
                xPercent = 25f, yPercent = 72f, widthDp = 56, heightDp = 48, opacity = 0.85f, cornerRadiusDp = 14,
                showMode = ControlShowMode.GAME
            )
        )
        return defaults + extras
    }

    private fun redstoneLayout(defaults: List<CustomControlButton>): List<CustomControlButton> {
        val extras = listOf(
            CustomControlButton(
                id = "red_f3", name = "F3", keyCode = LwjglGlfwKeycode.GLFW_KEY_F3,
                xPercent = 66f, yPercent = 10f, widthDp = 48, heightDp = 36, opacity = 0.85f, cornerRadiusDp = 10,
                showMode = ControlShowMode.GAME
            ),
            CustomControlButton(
                id = "red_pick", name = "CHỌN KHỐI", isMouseButton = true, mouseButton = 2,
                xPercent = 72f, yPercent = 38f, widthDp = 62, heightDp = 44, opacity = 0.88f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            ),
            CustomControlButton(
                id = "red_chat", name = "LỆNH (/)", keyCode = LwjglGlfwKeycode.GLFW_KEY_SLASH,
                xPercent = 72f, yPercent = 24f, widthDp = 58, heightDp = 40, opacity = 0.85f, cornerRadiusDp = 12,
                showMode = ControlShowMode.GAME
            )
        )
        return defaults + extras
    }

    private fun minigameLayout(defaults: List<CustomControlButton>): List<CustomControlButton> {
        return withoutAnalog(
            defaults,
            labels = listOf("W", "A", "S", "D"),
            keys = listOf(
                LwjglGlfwKeycode.GLFW_KEY_W, LwjglGlfwKeycode.GLFW_KEY_A,
                LwjglGlfwKeycode.GLFW_KEY_S, LwjglGlfwKeycode.GLFW_KEY_D
            )
        ).map { b ->
            if (b.id == "key_jump") b.copy(widthDp = 74, heightDp = 74, opacity = 0.90f) else b
        }
    }

    /** [labels] dan [keys] berurutan: atas, kiri, bawah, kanan. */
    private fun withoutAnalog(
        defaults: List<CustomControlButton>,
        labels: List<String>,
        keys: List<Int>
    ): List<CustomControlButton> {
        // Papan arah di tempat joystick bawaan. Posisi dalam persen layar sedangkan ukuran tombol tetap dalam dp, jadi
        // jaraknya diatur supaya tombol tidak bertumpuk pada layar landscape mulai sekitar 640 x 300 dp.
        val centerX = 13.2f
        val centerY = 72f
        val stepX = 8.3f
        val stepY = 16.5f
        val positions = listOf(
            Pair(centerX, centerY - stepY),
            Pair(centerX - stepX, centerY),
            Pair(centerX, centerY + stepY),
            Pair(centerX + stepX, centerY)
        )
        val ids = listOf("dpad_up", "dpad_left", "dpad_down", "dpad_right")
        val pad = ArrayList<CustomControlButton>()
        for (i in 0 until 4) {
            pad.add(
                CustomControlButton(
                    id = ids[i], name = labels[i], keyCode = keys[i],
                    xPercent = positions[i].first, yPercent = positions[i].second,
                    widthDp = 46, heightDp = 46, opacity = 0.9f, cornerRadiusDp = 14,
                    showMode = ControlShowMode.GAME
                )
            )
        }
        val sprint = CustomControlButton(
            id = "key_sprint", name = "SPRINT", keyCode = LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, isToggle = true,
            xPercent = 31f, yPercent = 62f, widthDp = 52, heightDp = 52, opacity = 0.9f, cornerRadiusDp = 26,
            showMode = ControlShowMode.GAME
        )
        return defaults.filter { !it.isJoystick } + pad + sprint
    }
}
