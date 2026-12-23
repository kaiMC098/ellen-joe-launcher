package com.israadev.nuxlauncher.core.hud

import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.extension.HudProfile

/**
 * Satu jenis elemen HUD bawaan yang bisa ditambahkan ke profil.
 *
 * [kind] adalah nilai stabil yang disimpan di JSON ([HudElement.kind]); jangan mengganti namanya,
 * tambahkan jenis baru saja. [properties] adalah nilai awal untuk elemen jenis itu.
 */
data class HudElementPreset(
    val kind: String,
    val label: String,
    val description: String,
    val properties: Map<String, String> = emptyMap(),
    /** Posisi awal di layar (persen), biasanya sudut supaya tidak menutupi tengah. */
    val xPercent: Float = 50f,
    val yPercent: Float = 50f
)

/**
 * Daftar elemen HUD bawaan: penampil informasi dan aksi.
 *
 * Aksi disimpan sebagai elemen biasa (`kind = "action:..."`) dengan properti yang menjelaskan
 * perilakunya, jadi mesin HUD mana pun (di game Java, Starling, atau pratinjau editor) tinggal
 * membaca [HudElement.properties] tanpa model baru.
 */
object HudElementCatalog {

    const val FPS = "fps"
    const val CROSSHAIR = "crosshair"
    const val COORDINATES = "coordinates"
    const val KEYSTROKES = "keystrokes"
    const val ACTION_VIRTUAL_MOUSE = "action:virtual_mouse"

    /** Properti aksi: `toggle` (sekali tekan menyalakan/mematikan) atau `hold` (tekan tahan). */
    const val PROPERTY_ACTION = "action"
    const val ACTION_TOGGLE = "toggle"
    const val ACTION_HOLD = "hold"

    private val builtInPresets = listOf(
        HudElementPreset(
            kind = FPS,
            label = "FPS",
            description = "Angka FPS dan info RAM di pojok.",
            xPercent = 4f,
            yPercent = 4f
        ),
        HudElementPreset(
            kind = CROSSHAIR,
            label = "Crosshair",
            description = "Tanda bidik di tengah layar.",
            xPercent = 50f,
            yPercent = 50f
        ),
        HudElementPreset(
            kind = COORDINATES,
            label = "Koordinat",
            description = "Posisi pemain (X, Y, Z).",
            xPercent = 4f,
            yPercent = 12f
        ),
        HudElementPreset(
            kind = KEYSTROKES,
            label = "Tombol ditekan",
            description = "WASD dan tombol lain yang sedang ditekan.",
            xPercent = 4f,
            yPercent = 20f
        ),
        HudElementPreset(
            kind = ACTION_VIRTUAL_MOUSE,
            label = "Virtual Mouse on/off",
            description = "Tombol aksi untuk menyalakan atau mematikan kursor virtual.",
            properties = mapOf(PROPERTY_ACTION to ACTION_TOGGLE),
            xPercent = 88f,
            yPercent = 12f
        )
    )

    /**
     * Presets contributed by launcher mods, per owner (an owner replaces its whole list).
     * Kept separate from the built-ins so disabling a mod removes exactly its entries.
     */
    private val externalPresets = LinkedHashMap<String, List<HudElementPreset>>()

    fun presets(): List<HudElementPreset> = synchronized(externalPresets) {
        builtInPresets + externalPresets.values.flatten()
    }

    /** Adds or replaces the presets of one owner; an empty list removes the owner. */
    fun setExternalPresets(owner: String, presets: List<HudElementPreset>) {
        if (owner.isBlank()) return
        synchronized(externalPresets) {
            if (presets.isEmpty()) externalPresets.remove(owner) else externalPresets[owner] = presets
        }
    }

    fun clearExternalPresets(owner: String) {
        synchronized(externalPresets) { externalPresets.remove(owner) }
    }

    fun preset(kind: String): HudElementPreset? = presets().firstOrNull { it.kind == kind }

    /** True bila elemen ini aksi virtual mouse. */
    fun isVirtualMouse(element: HudElement): Boolean = element.kind == ACTION_VIRTUAL_MOUSE

    /** Profil baru yang berguna langsung: FPS dan crosshair. */
    fun defaultElements(): List<HudElement> = listOfNotNull(
        newElement(FPS, id = FPS),
        newElement(CROSSHAIR, id = CROSSHAIR)
    )

    /**
     * Membuat elemen dari [kind] dengan id unik terhadap [existing].
     * Null bila jenisnya tidak dikenal atau batas elemen sudah penuh.
     */
    fun newElement(
        kind: String,
        existing: List<HudElement> = emptyList(),
        id: String = baseId(kind)
    ): HudElement? {
        val preset = preset(kind) ?: return null
        if (existing.size >= HudProfile.MAX_ELEMENTS) return null
        return HudElement(
            id = uniqueId(id, existing),
            kind = kind,
            enabled = true,
            xPercent = HudCoordinates.clampPercent(preset.xPercent),
            yPercent = HudCoordinates.clampPercent(preset.yPercent),
            scale = 1f,
            properties = preset.properties
        )
    }

    /** Id dasar dari jenis: "action:virtual_mouse" -> "virtual_mouse". */
    fun baseId(kind: String): String =
        kind.substringAfterLast(':')
            .lowercase()
            .replace(Regex("[^a-z0-9._-]"), "_")
            .trimStart('_', '.', '-')
            .ifBlank { "element" }
            .take(48)

    /** Menambahkan akhiran angka bila [id] sudah dipakai. */
    fun uniqueId(id: String, existing: List<HudElement>): String {
        val used = existing.mapTo(HashSet()) { it.id }
        if (id !in used) return id
        var n = 2
        while ("${id}_$n" in used) n++
        return "${id}_$n".take(64)
    }
}
