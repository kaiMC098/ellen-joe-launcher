package com.israadev.nuxlauncher.core.hud

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File

/**
 * Menyimpan profil HUD mana yang menjadi bawaan untuk satu instance.
 *
 * Dipisah dari [com.israadev.nuxlauncher.core.extension.HudProfileRepository] supaya penyimpanan
 * profil (JSON per profil, bisa diganti plugin) dan pilihan bawaan (satu id per instance) tidak
 * saling mengunci.
 */
interface HudDefaultProfileStore {
    /** Id profil bawaan instance, atau null bila belum dipilih. */
    fun get(instanceId: String): String?

    /** Menetapkan bawaan; null menghapus pilihan. False bila penyimpanan gagal. */
    fun set(instanceId: String, profileId: String?): Boolean
}

/** Bawaan sementara di memori (dipakai tes dan sebelum penyimpanan berkas tersedia). */
class InMemoryHudDefaultProfileStore : HudDefaultProfileStore {
    private val values = HashMap<String, String>()

    @Synchronized
    override fun get(instanceId: String): String? = values[instanceId]

    @Synchronized
    override fun set(instanceId: String, profileId: String?): Boolean {
        if (profileId.isNullOrBlank()) values.remove(instanceId) else values[instanceId] = profileId
        return true
    }
}

/**
 * Bawaan per instance di satu berkas JSON kecil (`{ "inst_1": "hud_abc" }`).
 *
 * Berkas rusak atau berisi tipe lain dibaca sebagai kosong, bukan crash: pilihan bawaan selalu
 * bisa dibuat ulang dari editor. Penulisan memakai berkas sementara lalu diganti, jadi listrik
 * mati di tengah simpan tidak merusak berkas lama.
 */
class FileHudDefaultProfileStore(private val file: File) : HudDefaultProfileStore {

    @Synchronized
    override fun get(instanceId: String): String? = read()[instanceId]

    @Synchronized
    override fun set(instanceId: String, profileId: String?): Boolean {
        val current = read().toMutableMap()
        if (profileId.isNullOrBlank()) current.remove(instanceId) else current[instanceId] = profileId
        return write(current)
    }

    @Synchronized
    private fun read(): Map<String, String> {
        if (!file.isFile || file.length() > MAX_BYTES) return emptyMap()
        return try {
            val root = JsonParser.parseString(file.readText())
            if (!root.isJsonObject) return emptyMap()
            val out = LinkedHashMap<String, String>()
            for ((key, value) in root.asJsonObject.entrySet()) {
                if (value.isJsonPrimitive && value.asJsonPrimitive.isString) out[key] = value.asString
            }
            out
        } catch (_: Exception) {
            // JSON rusak: anggap belum ada pilihan bawaan.
            emptyMap()
        }
    }

    @Synchronized
    private fun write(values: Map<String, String>): Boolean = try {
        file.parentFile?.mkdirs()
        val json = JsonObject().apply { values.forEach { (k, v) -> addProperty(k, v) } }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.toString())
        if (file.exists() && !file.delete()) return false
        tmp.renameTo(file)
    } catch (_: Exception) {
        false
    }

    private companion object {
        /** Pilihan bawaan tidak pernah besar; berkas sebesar ini pasti bukan milik kita. */
        const val MAX_BYTES = 256L * 1024L
    }
}
