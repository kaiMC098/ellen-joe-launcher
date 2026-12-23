package com.israadev.nuxlauncher.core.ejmod

import com.israadev.nuxlauncher.core.utils.SafePaths
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/**
 * Hard limits for one .ejmod. A mod is untrusted input, so the reader stops at these caps before
 * allocating anything large: a zip bomb or a runaway archive fails with a normal error instead of
 * exhausting memory.
 */
data class EjmodLimits(
    val maxArchiveBytes: Long = 8L * 1024 * 1024,
    val maxEntries: Int = 64,
    val maxEntryBytes: Long = 1024L * 1024,
    val maxTotalBytes: Long = 4L * 1024 * 1024,
    val maxManifestBytes: Long = 64L * 1024
) {
    companion object {
        val Default = EjmodLimits()
    }
}

/** Files an .ejmod may contain. Anything else is rejected instead of silently extracted. */
object EjmodLayout {
    const val MANIFEST = "manifest.json"
    const val THEME = "theme.json"
    const val HUD = "hud.json"
    const val README = "README.md"
    const val LICENSE = "LICENSE"
    const val ICON = "icon.png"
    const val ASSET_DIR = "widgets/"

    private val ROOT_FILES = setOf(MANIFEST, THEME, HUD, README, LICENSE, ICON)
    private val ASSET_EXTENSIONS = setOf("txt", "json", "png", "jpg", "jpeg", "webp")
    private val ASSET_NAME = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")

    /** True for the known root files and for simple files under widgets/. */
    fun isAllowedEntry(name: String): Boolean {
        if (name in ROOT_FILES) return true
        if (!name.startsWith(ASSET_DIR)) return false
        val rest = name.removePrefix(ASSET_DIR)
        if (rest.isEmpty() || rest.contains('/')) return false
        if (!ASSET_NAME.matches(rest)) return false
        return rest.substringAfterLast('.', "").lowercase() in ASSET_EXTENSIONS
    }
}

/** A parsed archive: the mod and the exact files it contains (already size-capped). */
data class EjmodArchiveContent(
    val pkg: EjmodPackage,
    val files: Map<String, ByteArray>
)

/**
 * Safe reader for .ejmod ZIP files.
 *
 * Every entry name goes through [SafePaths.resolveInside] against a guard root before it is read,
 * so a Zip Slip entry ("../x", an absolute path, a symlinked parent) is rejected. Entry count and
 * uncompressed sizes are capped by [EjmodLimits], and only [EjmodLayout] files are accepted.
 *
 * Pure Kotlin/JVM: no Android classes, so it runs in unit tests.
 */
object EjmodArchive {

    fun read(
        file: File,
        launcherVersion: String,
        limits: EjmodLimits = EjmodLimits.Default
    ): EjmodResult<EjmodArchiveContent> {
        if (!file.isFile) return invalid(EjmodError.NOT_FOUND, "Mod file not found")
        if (file.length() > limits.maxArchiveBytes) {
            return invalid(EjmodError.TOO_LARGE, "Archive is larger than ${limits.maxArchiveBytes} bytes")
        }
        // ZipFile only reads the central directory; entry contents stay capped below.
        var zip: ZipFile? = null
        try {
            zip = ZipFile(file)
            val files = LinkedHashMap<String, ByteArray>()
            var total = 0L
            var count = 0
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val name = entry.name.replace('\\', '/')
                if (entry.isDirectory) {
                    // Directories are not extracted, but a traversal directory is still suspicious.
                    if (SafePaths.resolveInside(guardRoot(), name) == null) {
                        return invalid(EjmodError.UNSAFE_ENTRY, "Unsafe entry '$name'")
                    }
                    continue
                }
                count++
                if (count > limits.maxEntries) {
                    return invalid(EjmodError.TOO_MANY_ENTRIES, "More than ${limits.maxEntries} entries")
                }
                // Zip Slip guard: the canonical target must stay inside the guard root.
                if (SafePaths.resolveInside(guardRoot(), name) == null) {
                    return invalid(EjmodError.UNSAFE_ENTRY, "Unsafe entry '$name'")
                }
                if (!EjmodLayout.isAllowedEntry(name)) {
                    return invalid(EjmodError.UNEXPECTED_ENTRY, "Entry '$name' is not part of the .ejmod layout")
                }
                if (name in files) {
                    return invalid(EjmodError.UNEXPECTED_ENTRY, "Duplicate entry '$name'")
                }
                val max = maxFor(name, limits)
                if (entry.size > max) {
                    return invalid(EjmodError.TOO_LARGE, "Entry '$name' is larger than $max bytes")
                }
                val bytes = readBounded(zip.getInputStream(entry), max)
                    ?: return invalid(EjmodError.TOO_LARGE, "Entry '$name' is larger than $max bytes")
                total += bytes.size
                if (total > limits.maxTotalBytes) {
                    return invalid(EjmodError.TOO_LARGE, "Unpacked mod is larger than ${limits.maxTotalBytes} bytes")
                }
                files[name] = bytes
            }
            return EjmodPackageParser.parse(files, launcherVersion)
                .let { result ->
                    when (result) {
                        is EjmodResult.Ok -> EjmodResult.Ok(EjmodArchiveContent(result.value, files))
                        is EjmodResult.Invalid -> result
                    }
                }
        } catch (t: Exception) {
            return invalid(EjmodError.CORRUPT_ZIP, "Cannot read archive: ${t.message ?: t.javaClass.simpleName}")
        } finally {
            try {
                zip?.close()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Reads an already extracted mod folder (installer output). The same layout rules and caps
     * apply, and each file is resolved with [SafePaths.resolveInside] so a hand-made symlink
     * cannot point outside the folder.
     */
    fun readDirectory(
        dir: File,
        launcherVersion: String,
        limits: EjmodLimits = EjmodLimits.Default
    ): EjmodResult<EjmodPackage> {
        if (!dir.isDirectory) return invalid(EjmodError.NOT_FOUND, "Mod folder not found")
        val files = LinkedHashMap<String, ByteArray>()
        var total = 0L

        fun add(rel: String): EjmodError? {
            if (!EjmodLayout.isAllowedEntry(rel)) {
                return EjmodError(EjmodError.UNEXPECTED_ENTRY, "Entry '$rel' is not part of the .ejmod layout")
            }
            val target = SafePaths.resolveInside(dir, rel)
                ?: return EjmodError(EjmodError.UNSAFE_ENTRY, "Unsafe entry '$rel'")
            if (!target.isFile) return EjmodError(EjmodError.UNEXPECTED_ENTRY, "Entry '$rel' is not a file")
            val max = maxFor(rel, limits)
            if (target.length() > max) return EjmodError(EjmodError.TOO_LARGE, "Entry '$rel' is larger than $max bytes")
            val bytes = try {
                target.readBytes()
            } catch (t: Exception) {
                return EjmodError(EjmodError.NOT_FOUND, "Cannot read '$rel': ${t.message ?: t.javaClass.simpleName}")
            }
            if (bytes.size > max) return EjmodError(EjmodError.TOO_LARGE, "Entry '$rel' is larger than $max bytes")
            total += bytes.size
            if (total > limits.maxTotalBytes) {
                return EjmodError(EjmodError.TOO_LARGE, "Mod folder is larger than ${limits.maxTotalBytes} bytes")
            }
            files[rel] = bytes
            return null
        }

        for (child in dir.listFiles().orEmpty()) {
            if (child.isDirectory) {
                if (child.name != EjmodLayout.ASSET_DIR.removeSuffix("/")) {
                    return invalid(EjmodError.UNEXPECTED_ENTRY, "Folder '${child.name}' is not part of the .ejmod layout")
                }
                for (asset in child.listFiles().orEmpty()) {
                    if (asset.isDirectory) {
                        return invalid(EjmodError.UNEXPECTED_ENTRY, "Nested folder '${asset.name}'")
                    }
                    add(EjmodLayout.ASSET_DIR + asset.name)?.let { return EjmodResult.Invalid(it) }
                }
            } else {
                add(child.name)?.let { return EjmodResult.Invalid(it) }
            }
        }
        return EjmodPackageParser.parse(files, launcherVersion)
    }

    /** Root used only for the canonical-path check; no file is ever written there. */
    private fun guardRoot(): File = File(System.getProperty("java.io.tmpdir") ?: ".")

    private fun maxFor(name: String, limits: EjmodLimits): Long =
        if (name == EjmodLayout.MANIFEST) limits.maxManifestBytes else limits.maxEntryBytes

    private fun readBounded(input: InputStream, max: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        input.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > max) return null
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray()
    }
}

/**
 * Validates the file set of a mod and builds an [EjmodPackage]. Shared by archive and folder
 * readers so both enforce the same schema.
 */
internal object EjmodPackageParser {

    fun parse(files: Map<String, ByteArray>, launcherVersion: String): EjmodResult<EjmodPackage> {
        val manifestBytes = files[EjmodLayout.MANIFEST]
            ?: return invalid(EjmodError.MISSING_MANIFEST, "manifest.json is missing")
        val manifest = EjmodManifest.fromJson(text(manifestBytes))
            ?: return invalid(EjmodError.INVALID_MANIFEST, "manifest.json is not valid JSON or has wrong field types")
        if (manifest.apiVersion !in EjmodManifest.SUPPORTED_API_VERSIONS) {
            return invalid(
                EjmodError.UNSUPPORTED_API,
                "apiVersion ${manifest.apiVersion} is not supported (this launcher reads ${EjmodManifest.API_VERSION})"
            )
        }
        val unknown = manifest.permissions.firstOrNull { it !in EjmodPermissions.ALL }
        if (unknown != null) {
            return invalid(EjmodError.UNKNOWN_PERMISSION, "Unknown permission '$unknown'")
        }
        val problems = manifest.validate()
        if (problems.isNotEmpty()) {
            return invalid(EjmodError.INVALID_MANIFEST, problems.joinToString("; "))
        }
        if (!EjmodVersions.isAtLeast(launcherVersion, manifest.minLauncherVersion)) {
            return invalid(
                EjmodError.INCOMPATIBLE_VERSION,
                "Mod needs launcher ${manifest.minLauncherVersion} or newer"
            )
        }

        val themeBytes = files[EjmodLayout.THEME]
        val theme = if (themeBytes != null) {
            if (!manifest.hasPermission(EjmodPermissions.THEME)) {
                return invalid(EjmodError.PERMISSION_MISSING, "theme.json needs the '${EjmodPermissions.THEME}' permission")
            }
            val parsed = EjmodThemePreset.fromJson(text(themeBytes))
                ?: return invalid(EjmodError.INVALID_THEME, "theme.json is not valid JSON or has no accent")
            val themeProblems = parsed.validate()
            if (themeProblems.isNotEmpty()) {
                return invalid(EjmodError.INVALID_THEME, themeProblems.joinToString("; "))
            }
            parsed
        } else {
            null
        }
        if (manifest.hasPermission(EjmodPermissions.THEME) && theme == null) {
            return invalid(EjmodError.MISSING_RESOURCE, "'${EjmodPermissions.THEME}' permission needs theme.json")
        }

        val hudBytes = files[EjmodLayout.HUD]
        val hud = if (hudBytes != null) {
            if (!manifest.hasPermission(EjmodPermissions.HUD_WIDGETS)) {
                return invalid(
                    EjmodError.PERMISSION_MISSING,
                    "hud.json needs the '${EjmodPermissions.HUD_WIDGETS}' permission"
                )
            }
            val parsed = EjmodHudConfig.fromJson(text(hudBytes))
                ?: return invalid(EjmodError.INVALID_HUD, "hud.json is not valid JSON or has no widgets array")
            val hudProblems = parsed.validate()
            if (hudProblems.isNotEmpty()) {
                return invalid(EjmodError.INVALID_HUD, hudProblems.joinToString("; "))
            }
            parsed
        } else {
            null
        }
        if (manifest.hasPermission(EjmodPermissions.HUD_WIDGETS) && hud == null) {
            return invalid(EjmodError.MISSING_RESOURCE, "'${EjmodPermissions.HUD_WIDGETS}' permission needs hud.json")
        }

        val assets = files.filterKeys { it.startsWith(EjmodLayout.ASSET_DIR) }
        return EjmodResult.Ok(EjmodPackage(manifest, theme, hud, assets))
    }

    private fun text(bytes: ByteArray): String = String(bytes, Charsets.UTF_8)
}
