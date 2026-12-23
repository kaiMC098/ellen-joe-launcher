package com.israadev.nuxlauncher.core.assistant2d

import java.io.File

/**
 * Referensi aset yang bisa digambar:
 * - [Drawable]: nama resource di `res/drawable` atau `res/drawable-nodpi` (tanpa ekstensi).
 * - [LocalFile]: berkas PNG/WebP milik pengguna di `filesDir/assistant_2d/`.
 */
sealed interface AssistantAssetRef {
    data class Drawable(val name: String, val fallbackIndex: Int = 0) : AssistantAssetRef
    data class LocalFile(val file: File) : AssistantAssetRef
}

/**
 * Peta nama aset: (seragam, emosi) → nama drawable dan jalur berkas lokal.
 *
 * Konvensi nama sengaja sederhana supaya pengguna bisa menaruh PNG/WebP sendiri TANPA mengubah
 * kode Kotlin:
 *
 * ```
 * res/drawable-nodpi/ellen_<seragam>_<emosi>.webp   (atau .png)
 * filesDir/assistant_2d/<seragam>/<emosi>.webp      (atau .png)
 * ```
 *
 * Urutan pencarian di UI: berkas lokal (override pengguna) → drawable spesifik →
 * `<seragam>_idle` → `maid_default_<emosi>` → `ellen_assistant_base` (placeholder vektor).
 * Daftar lengkap jalur ada di `docs/assistant-2d.md`.
 */
object AssistantAssetRegistry {
    /** Folder di `filesDir` untuk paket gambar pengguna. */
    const val CUSTOM_ROOT = "assistant_2d"

    /** Placeholder vektor bawaan bila tidak ada aset yang cocok. */
    const val BASE_DRAWABLE = "ellen_assistant_base"

    /** Nama drawable untuk satu kombinasi seragam+emosi. */
    fun drawableName(outfit: EllenOutfit, emotion: AssistantEmotion): String =
        "ellen_${outfit.id}_${emotion.id}"

    /**
     * Rantai cadangan drawable, dari yang paling spesifik ke placeholder umum.
     * Indeks hasil = posisi di rantai (dipakai UI untuk tahu apakah masih placeholder).
     */
    fun fallbackChain(outfit: EllenOutfit, emotion: AssistantEmotion): List<String> = listOf(
        drawableName(outfit, emotion),
        drawableName(outfit, AssistantEmotion.IDLE),
        drawableName(EllenOutfit.MAID_DEFAULT, emotion),
        BASE_DRAWABLE
    ).distinct()

    /** Folder akar paket gambar pengguna. */
    fun customRoot(filesDir: File): File = File(filesDir, CUSTOM_ROOT)

    /** Folder akar paket gambar pengguna, dibuat bila belum ada. */
    fun ensureCustomRoot(filesDir: File): File = customRoot(filesDir).apply { mkdirs() }

    /**
     * Kandidat jalur relatif di [customRoot], dari yang paling spesifik ke cadangan idle.
     * Ekstensi yang didukung hanya png dan webp (huruf kecil).
     */
    fun localCandidates(outfit: EllenOutfit, emotion: AssistantEmotion): List<String> = listOf(
        "${outfit.id}/${emotion.id}.png",
        "${outfit.id}/${emotion.id}.webp",
        "${outfit.id}/idle.png",
        "${outfit.id}/idle.webp"
    ).distinct()

    /**
     * Berkas lokal pertama yang lolos validasi untuk (seragam, emosi), atau null.
     * Validasi ketat ada di [AssistantPackFiles].
     */
    fun resolveLocal(
        root: File,
        outfit: EllenOutfit,
        emotion: AssistantEmotion
    ): AssistantPackFiles.Result.Valid? =
        localCandidates(outfit, emotion).firstNotNullOfOrNull { relative ->
            AssistantPackFiles.validate(root, File(root, relative)) as? AssistantPackFiles.Result.Valid
        }

    /** Semua berkas paket pengguna yang valid di [root] (maksimal dua tingkat). */
    fun listLocalAssets(root: File): List<AssistantPackFiles.Result.Valid> {
        val files = root.walkTopDown()
            .maxDepth(2)
            .filter { it.isFile }
            .toList()
        return files.mapNotNull { AssistantPackFiles.validate(root, it) as? AssistantPackFiles.Result.Valid }
            .sortedBy { it.relativePath }
    }
}

/**
 * Validasi ketat berkas gambar pengguna. Semua jalur dikerjakan di JVM biasa sehingga bisa diuji
 * tanpa perangkat Android.
 *
 * Aturan:
 * - Harus ada, berkas biasa, dan berada DI DALAM [root] (bukan lewat `..`, bukan symlink).
 * - Kedalaman maksimal 2 segmen: `<seragam>/<emosi>.png`.
 * - Nama segmen huruf kecil: `[a-z0-9][a-z0-9_]*`.
 * - Ekstensi hanya `png` atau `webp`.
 * - Ukuran 1 byte sampai [MAX_BYTES] (8 MB).
 */
object AssistantPackFiles {
    const val MAX_BYTES: Long = 8L * 1024 * 1024

    val ALLOWED_EXTENSIONS: Set<String> = setOf("png", "webp")

    private val SEGMENT = Regex("^[a-z0-9][a-z0-9_]*$")
    private val FILE_NAME = Regex("^([a-z0-9][a-z0-9_]*)\\.(png|webp)$")

    sealed interface Result {
        data class Valid(val file: File, val relativePath: String) : Result
        data class Invalid(val reason: Reason) : Result
    }

    enum class Reason {
        NOT_FOUND,
        NOT_A_FILE,
        OUTSIDE_ROOT,
        UNSAFE_PATH,
        BAD_NAME,
        BAD_EXTENSION,
        TOO_DEEP,
        EMPTY,
        TOO_LARGE
    }

    fun validate(root: File, candidate: File): Result {
        if (!candidate.exists()) return Result.Invalid(Reason.NOT_FOUND)
        if (!candidate.isFile) return Result.Invalid(Reason.NOT_A_FILE)
        val absoluteRoot = root.absoluteFile.normalize()
        val absoluteCandidate = candidate.absoluteFile.normalize()
        if (!absoluteCandidate.toPath().startsWith(absoluteRoot.toPath())) {
            return Result.Invalid(Reason.OUTSIDE_ROOT)
        }
        val canonicalRoot = try {
            root.canonicalFile
        } catch (_: Throwable) {
            return Result.Invalid(Reason.UNSAFE_PATH)
        }
        val canonical = try {
            candidate.canonicalFile
        } catch (_: Throwable) {
            return Result.Invalid(Reason.UNSAFE_PATH)
        }
        if (!canonical.toPath().startsWith(canonicalRoot.toPath())) {
            return Result.Invalid(Reason.OUTSIDE_ROOT)
        }
        val relative = canonical.relativeTo(canonicalRoot).invariantSeparatorsPath
        // Symlink ditolak: jalur relatif yang terlihat harus sama dengan jalur relatif yang asli.
        // Perbandingan relatif ini tetap aman bila folder akar sendiri adalah symlink (mis. /var di macOS).
        if (absoluteCandidate.relativeTo(absoluteRoot).invariantSeparatorsPath != relative) {
            return Result.Invalid(Reason.UNSAFE_PATH)
        }
        val segments = relative.split('/')
        if (segments.size > 2) return Result.Invalid(Reason.TOO_DEEP)
        if (segments.any { it.startsWith(".") }) return Result.Invalid(Reason.BAD_NAME)
        val dirs = segments.dropLast(1)
        if (dirs.any { !SEGMENT.matches(it) }) return Result.Invalid(Reason.BAD_NAME)
        val fileName = segments.last()
        val match = FILE_NAME.matchEntire(fileName) ?: run {
            val extension = fileName.substringAfterLast('.', "").lowercase()
            return Result.Invalid(
                if (extension in ALLOWED_EXTENSIONS) Reason.BAD_NAME else Reason.BAD_EXTENSION
            )
        }
        if (match.groupValues[2] !in ALLOWED_EXTENSIONS) return Result.Invalid(Reason.BAD_EXTENSION)
        val length = canonical.length()
        if (length <= 0L) return Result.Invalid(Reason.EMPTY)
        if (length > MAX_BYTES) return Result.Invalid(Reason.TOO_LARGE)
        return Result.Valid(canonical, relative)
    }
}
