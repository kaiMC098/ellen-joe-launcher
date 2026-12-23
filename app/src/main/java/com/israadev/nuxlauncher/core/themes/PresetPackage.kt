package com.israadev.nuxlauncher.core.themes

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Format paket preset Ellen Joe Launcher: satu berkas ZIP kecil dengan ekstensi
 * `.ejtheme` (tema + wallpaper) atau `.ejconf` (konfigurasi + HUD).
 *
 * Isi paket:
 * - `manifest.json`: `schema`, `version`, `kind`, `createdAt`, dan daftar `components`;
 * - `payload/<komponen>.json`: satu berkas JSON untuk tiap komponen yang dipilih
 *   (`hud`, `glass`, `renderer`, `java`, `wallpaper`).
 *
 * Aturan baca sengaja ketat:
 * - hanya nama entri di daftar putih yang diterima (tidak ada jalur keluar folder / zip-slip),
 *   tanpa entri ganda dan tanpa folder;
 * - ukuran berkas, jumlah entri, ukuran tiap entri, dan total hasil dekompresi dibatasi
 *   (melindungi dari zip bomb);
 * - `schema` dan `version` manifest harus dikenal; versi lebih baru ditolak dengan pesan;
 * - komponen yang tercatat harus punya payload, dan payload tanpa catatan ditolak;
 * - kolom yang tidak dikenal di manifest diabaikan, dan payload diteruskan apa adanya
 *   (penerapnya hanya membaca kolom yang dikenal).
 *
 * Semua di sini Kotlin murni (Gson + java.util.zip), jadi bisa diuji tanpa Android.
 */
object PresetFormat {
    const val SCHEMA = "ellenjoe.preset"
    const val VERSION = 1

    const val MANIFEST_ENTRY = "manifest.json"
    const val PAYLOAD_DIR = "payload/"

    /** Batas ukuran berkas paket (ZIP utuh). */
    const val MAX_PACKAGE_BYTES = 4 * 1024 * 1024L

    /** Batas total isi setelah dekompresi, semua entri digabung. */
    const val MAX_TOTAL_UNCOMPRESSED_BYTES = 8 * 1024 * 1024L

    /** Batas satu entri setelah dekompresi. */
    const val MAX_ENTRY_BYTES = 2 * 1024 * 1024L

    /** Batas jumlah entri: manifest + paling banyak lima payload. */
    const val MAX_ENTRIES = 8

    fun payloadEntry(component: PresetComponent): String = "$PAYLOAD_DIR${component.fileName}"

    /** Nama berkas untuk menyimpan jenis paket ini: `ellenjoe.ejtheme` / `ellenjoe.ejconf`. */
    fun fileName(kind: PresetKind, base: String = "ellenjoe"): String = "$base.${kind.extension}"

    /** Jenis paket dari nama berkas, atau null bila ekstensinya bukan milik paket preset. */
    fun kindForFileName(name: String): PresetKind? =
        PresetKind.entries.firstOrNull { name.endsWith(".${it.extension}", ignoreCase = true) }

    /**
     * Nama entri aman: relatif, satu tingkat folder saja (`payload/berkas.json`), tanpa `..`,
     * tanpa garis miring terbalik, tanpa huruf kontrol, dan tidak absolut. Entri yang lolos
     * juga harus ada di daftar putih pembaca, jadi ini lapisan kedua, bukan satu-satunya.
     */
    internal fun isSafeEntryName(name: String): Boolean {
        if (name.isBlank() || name.length > 128) return false
        if (name.startsWith("/") || name.startsWith("\\")) return false
        if (name.contains('\\')) return false
        if (name.contains("..")) return false
        if (name.any { it.code < 0x20 || it == ':' }) return false
        val parts = name.split('/')
        if (parts.size > 2) return false
        if (parts.any { it.isEmpty() }) return false
        return true
    }
}

/** Komponen yang bisa ikut dalam satu paket preset. Urutan di sini adalah urutan tulis. */
enum class PresetComponent(val id: String, val fileName: String, val label: String) {
    HUD("hud", "hud.json", "HUD"),
    GLASS("glass", "glass.json", "Liquid Glass"),
    RENDERER("renderer", "renderer.json", "Renderer"),
    JAVA("java", "java.json", "Java"),
    WALLPAPER("wallpaper", "wallpaper.json", "Wallpaper");

    companion object {
        fun fromId(id: String?): PresetComponent? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

/** Jenis paket: tema (tema + wallpaper) atau konfigurasi (config/HUD). */
enum class PresetKind(
    val id: String,
    val extension: String,
    val label: String,
    val description: String
) {
    THEME(
        "theme",
        "ejtheme",
        "Tema siap pakai",
        "Tema + wallpaper"
    ),
    CONFIG(
        "config",
        "ejconf",
        "Simpan pengaturan",
        "Konfigurasi + HUD"
    );

    /** Komponen yang dipilih lebih dulu saat pengguna membuka kartu ini. */
    val defaultComponents: List<PresetComponent>
        get() = when (this) {
            THEME -> listOf(PresetComponent.GLASS, PresetComponent.WALLPAPER)
            CONFIG -> listOf(PresetComponent.HUD, PresetComponent.RENDERER, PresetComponent.JAVA)
        }

    companion object {
        fun fromId(id: String?): PresetKind? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

/** Isi `manifest.json`. Kolom tak dikenal diabaikan saat membaca. */
data class PresetManifest(
    val kind: PresetKind,
    val components: List<PresetComponent>,
    val createdAt: Long = 0L,
    val version: Int = PresetFormat.VERSION
) {
    fun toJson(): JsonObject = JsonObject().apply {
        addProperty("schema", PresetFormat.SCHEMA)
        addProperty("version", version)
        addProperty("kind", kind.id)
        addProperty("createdAt", createdAt)
        add("components", JsonArray().apply {
            components.forEach { add(it.id) }
        })
    }

    companion object {
        /**
         * Membaca manifest dengan ketat: skema dan versi harus sama dengan yang dikenal,
         * jenis paket harus sah, dan daftar komponen harus unik serta tidak kosong.
         * Kolom lain diabaikan. Null = manifest tidak sah (versi berbeda diperiksa terpisah
         * oleh pembaca supaya pesannya bisa lebih jelas).
         */
        fun fromJson(obj: JsonObject): PresetManifest? {
            val schema = obj.primitive("schema")?.takeIf { it.isString }?.asString
            if (schema != PresetFormat.SCHEMA) return null
            val version = obj.primitive("version")?.takeIf { it.isNumber }?.asInt ?: return null
            if (version != PresetFormat.VERSION) return null
            val kind = PresetKind.fromId(obj.primitive("kind")?.takeIf { it.isString }?.asString) ?: return null
            val array = obj.get("components")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
            val components = LinkedHashSet<PresetComponent>()
            for (element in array) {
                if (!element.isJsonPrimitive || !element.asJsonPrimitive.isString) return null
                val component = PresetComponent.fromId(element.asString) ?: return null
                if (!components.add(component)) return null
            }
            if (components.isEmpty()) return null
            val createdAt = obj.primitive("createdAt")?.takeIf { it.isNumber }?.asLong ?: 0L
            return PresetManifest(
                kind = kind,
                components = components.toList(),
                createdAt = createdAt,
                version = version
            )
        }
    }
}

/** Alasan paket ditolak. Teksnya pesan pendek berbahasa Indonesia untuk ditampilkan. */
enum class PresetError(val message: String) {
    EMPTY_SELECTION("Pilih minimal satu komponen"),
    PACKAGE_TOO_LARGE("Berkas paket terlalu besar"),
    NOT_A_ZIP("Berkas bukan paket preset yang valid"),
    TOO_MANY_ENTRIES("Paket berisi terlalu banyak berkas"),
    UNSAFE_ENTRY("Paket berisi nama berkas yang tidak aman"),
    UNKNOWN_ENTRY("Paket berisi berkas yang tidak dikenal"),
    DUPLICATE_ENTRY("Paket berisi berkas ganda"),
    ENTRY_TOO_LARGE("Isi paket melebihi batas ukuran"),
    MISSING_MANIFEST("Paket tidak punya manifest.json"),
    INVALID_MANIFEST("Manifest paket tidak valid"),
    UNSUPPORTED_VERSION("Versi paket lebih baru dari yang didukung launcher ini"),
    MISSING_PAYLOAD("Komponen yang tercatat tidak punya data"),
    UNDECLARED_PAYLOAD("Paket berisi data yang tidak tercatat di manifest"),
    INVALID_PAYLOAD("Data komponen tidak valid"),
    WRITE_FAILED("Gagal menulis berkas paket")
}

sealed interface PresetWriteResult {
    data class Ok(val bytes: ByteArray) : PresetWriteResult
    data class Failed(val error: PresetError, val detail: String = "") : PresetWriteResult
}

sealed interface PresetReadResult {
    data class Ok(
        val manifest: PresetManifest,
        val payloads: Map<PresetComponent, JsonObject>
    ) : PresetReadResult

    data class Failed(val error: PresetError, val detail: String = "") : PresetReadResult
}

/**
 * Penulis dan pembaca paket preset. Penulisan ke berkas memakai berkas sementara lalu
 * diganti namanya (atomik), jadi paket lama tidak pernah tertinggal setengah tertulis.
 */
object PresetPackage {

    /**
     * Menyusun paket di memori. [payloads] hanya berisi komponen yang dipilih; komponen
     * yang tidak dipilih tidak ditulis sama sekali.
     */
    fun encode(
        kind: PresetKind,
        payloads: Map<PresetComponent, JsonObject>,
        createdAt: Long = System.currentTimeMillis()
    ): PresetWriteResult {
        if (payloads.isEmpty()) return PresetWriteResult.Failed(PresetError.EMPTY_SELECTION)
        val ordered = PresetComponent.entries.filter { it in payloads }
        val manifest = PresetManifest(kind = kind, components = ordered, createdAt = createdAt)
        val manifestBytes = manifest.toJson().toString().toByteArray(Charsets.UTF_8)
        val payloadBytes = ordered.associateWith { payloads.getValue(it).toString().toByteArray(Charsets.UTF_8) }

        var total = manifestBytes.size.toLong()
        for ((component, bytes) in payloadBytes) {
            if (bytes.size > PresetFormat.MAX_ENTRY_BYTES) {
                return PresetWriteResult.Failed(PresetError.ENTRY_TOO_LARGE, component.id)
            }
            total += bytes.size
        }
        if (total > PresetFormat.MAX_TOTAL_UNCOMPRESSED_BYTES) {
            return PresetWriteResult.Failed(PresetError.PACKAGE_TOO_LARGE)
        }

        return try {
            val buffer = ByteArrayOutputStream()
            ZipOutputStream(buffer, Charsets.UTF_8).use { zip ->
                zip.putNextEntry(entry(PresetFormat.MANIFEST_ENTRY))
                zip.write(manifestBytes)
                zip.closeEntry()
                for (component in ordered) {
                    zip.putNextEntry(entry(PresetFormat.payloadEntry(component)))
                    zip.write(payloadBytes.getValue(component))
                    zip.closeEntry()
                }
            }
            val bytes = buffer.toByteArray()
            if (bytes.size > PresetFormat.MAX_PACKAGE_BYTES) {
                PresetWriteResult.Failed(PresetError.PACKAGE_TOO_LARGE)
            } else {
                PresetWriteResult.Ok(bytes)
            }
        } catch (e: Exception) {
            PresetWriteResult.Failed(PresetError.WRITE_FAILED, e.message.orEmpty())
        }
    }

    /**
     * Membaca paket dari byte. [validatePayload] dipakai pemanggil untuk memeriksa arti isi
     * (mis. [PresetSettings.isValidPayload]); bawaannya menerima semua objek JSON.
     */
    fun decode(
        bytes: ByteArray,
        validatePayload: (PresetComponent, JsonObject) -> Boolean = { _, _ -> true }
    ): PresetReadResult {
        if (bytes.size > PresetFormat.MAX_PACKAGE_BYTES) {
            return PresetReadResult.Failed(PresetError.PACKAGE_TOO_LARGE)
        }
        if (bytes.isEmpty()) return PresetReadResult.Failed(PresetError.NOT_A_ZIP)
        // ZipInputStream diam saja untuk data yang bukan ZIP (berhenti tanpa entri), jadi
        // tanda tangan lokal di awal diperiksa lebih dulu supaya pesannya jelas.
        val zipMagic = bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() &&
            (
                (bytes[2] == 3.toByte() && bytes[3] == 4.toByte()) ||
                    (bytes[2] == 5.toByte() && bytes[3] == 6.toByte())
                )
        if (!zipMagic) return PresetReadResult.Failed(PresetError.NOT_A_ZIP)

        val allowed = (PresetComponent.entries.map { PresetFormat.payloadEntry(it) } + PresetFormat.MANIFEST_ENTRY).toSet()
        val entries = LinkedHashMap<String, ByteArray>()
        var total = 0L
        try {
            ZipInputStream(ByteArrayInputStream(bytes), Charsets.UTF_8).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    if (entry.isDirectory || name.endsWith("/")) {
                        return PresetReadResult.Failed(PresetError.UNKNOWN_ENTRY, name)
                    }
                    if (!PresetFormat.isSafeEntryName(name)) {
                        return PresetReadResult.Failed(PresetError.UNSAFE_ENTRY, name)
                    }
                    if (name !in allowed) {
                        return PresetReadResult.Failed(PresetError.UNKNOWN_ENTRY, name)
                    }
                    if (name in entries) {
                        return PresetReadResult.Failed(PresetError.DUPLICATE_ENTRY, name)
                    }
                    if (entries.size >= PresetFormat.MAX_ENTRIES) {
                        return PresetReadResult.Failed(PresetError.TOO_MANY_ENTRIES)
                    }
                    // Ukuran yang tercatat di header bisa berbohong; batas sebenarnya dijaga saat membaca.
                    if (entry.size > PresetFormat.MAX_ENTRY_BYTES) {
                        return PresetReadResult.Failed(PresetError.ENTRY_TOO_LARGE, name)
                    }
                    val remaining = PresetFormat.MAX_TOTAL_UNCOMPRESSED_BYTES - total
                    if (remaining <= 0L) {
                        return PresetReadResult.Failed(PresetError.ENTRY_TOO_LARGE, name)
                    }
                    val limit = minOf(PresetFormat.MAX_ENTRY_BYTES, remaining)
                    val data = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var read = 0L
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        read += n
                        if (read > limit) {
                            return PresetReadResult.Failed(PresetError.ENTRY_TOO_LARGE, name)
                        }
                        data.write(buffer, 0, n)
                    }
                    total += read
                    entries[name] = data.toByteArray()
                    zip.closeEntry()
                }
            }
        } catch (e: Exception) {
            return PresetReadResult.Failed(PresetError.NOT_A_ZIP, e.message.orEmpty())
        }

        val manifestBytes = entries[PresetFormat.MANIFEST_ENTRY]
            ?: return PresetReadResult.Failed(PresetError.MISSING_MANIFEST)

        val manifestObject = try {
            JsonParser.parseString(manifestBytes.toString(Charsets.UTF_8))
                .takeIf { it.isJsonObject }?.asJsonObject
        } catch (_: Exception) {
            null
        } ?: return PresetReadResult.Failed(PresetError.INVALID_MANIFEST)

        val version = manifestObject.primitive("version")?.takeIf { it.isNumber }?.asInt
        if (version != null && version > PresetFormat.VERSION) {
            return PresetReadResult.Failed(PresetError.UNSUPPORTED_VERSION, "versi $version")
        }
        val manifest = PresetManifest.fromJson(manifestObject)
            ?: return PresetReadResult.Failed(PresetError.INVALID_MANIFEST)

        val payloads = LinkedHashMap<PresetComponent, JsonObject>()
        for (component in manifest.components) {
            val raw = entries[PresetFormat.payloadEntry(component)]
                ?: return PresetReadResult.Failed(PresetError.MISSING_PAYLOAD, component.id)
            val obj = try {
                JsonParser.parseString(raw.toString(Charsets.UTF_8))
                    .takeIf { it.isJsonObject }?.asJsonObject
            } catch (_: Exception) {
                null
            } ?: return PresetReadResult.Failed(PresetError.INVALID_PAYLOAD, component.id)
            if (!validatePayload(component, obj)) {
                return PresetReadResult.Failed(PresetError.INVALID_PAYLOAD, component.id)
            }
            payloads[component] = obj
        }
        val expectedEntries = manifest.components.map { PresetFormat.payloadEntry(it) }.toSet()
        for (name in entries.keys) {
            if (name != PresetFormat.MANIFEST_ENTRY && name !in expectedEntries) {
                return PresetReadResult.Failed(PresetError.UNDECLARED_PAYLOAD, name)
            }
        }
        return PresetReadResult.Ok(manifest, payloads)
    }

    /**
     * Menulis paket ke [target] secara atomik: disusun penuh di memori, ditulis ke berkas
     * sementara di folder yang sama, lalu diganti nama. Gagal = berkas lama tidak tersentuh.
     */
    fun writeAtomic(
        target: File,
        kind: PresetKind,
        payloads: Map<PresetComponent, JsonObject>,
        createdAt: Long = System.currentTimeMillis()
    ): PresetWriteResult {
        val encoded = encode(kind, payloads, createdAt)
        if (encoded is PresetWriteResult.Failed) return encoded
        val bytes = (encoded as PresetWriteResult.Ok).bytes
        val dir = target.parentFile ?: return PresetWriteResult.Failed(PresetError.WRITE_FAILED)
        if (!dir.exists() && !dir.mkdirs()) return PresetWriteResult.Failed(PresetError.WRITE_FAILED)
        val tmp = File(dir, target.name + ".tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                out.flush()
                try {
                    out.fd.sync()
                } catch (_: Exception) {
                }
            }
            if (!tmp.renameTo(target)) {
                // Sebagian penyimpanan menolak rename ke berkas yang sudah ada.
                if (target.exists() && target.delete() && tmp.renameTo(target)) {
                    return PresetWriteResult.Ok(bytes)
                }
                tmp.delete()
                return PresetWriteResult.Failed(PresetError.WRITE_FAILED)
            }
            return PresetWriteResult.Ok(bytes)
        } catch (e: Exception) {
            tmp.delete()
            return PresetWriteResult.Failed(PresetError.WRITE_FAILED, e.message.orEmpty())
        }
    }

    /** Membaca paket dari berkas dengan batas ukuran yang sama seperti [decode]. */
    fun readFile(file: File): PresetReadResult {
        if (!file.isFile) return PresetReadResult.Failed(PresetError.NOT_A_ZIP)
        if (file.length() > PresetFormat.MAX_PACKAGE_BYTES) {
            return PresetReadResult.Failed(PresetError.PACKAGE_TOO_LARGE)
        }
        return try {
            decode(file.readBytes())
        } catch (e: Exception) {
            PresetReadResult.Failed(PresetError.NOT_A_ZIP, e.message.orEmpty())
        }
    }

    private fun entry(name: String): ZipEntry = ZipEntry(name).apply {
        // Waktu tetap: isi paket yang sama menghasilkan byte yang sama.
        time = 0L
    }
}

/** Primitif JSON bernama [key], atau null bila tidak ada / bukan primitif. */
internal fun JsonObject.primitive(key: String) =
    get(key)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
