package com.israadev.nuxlauncher.core.ejmod

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.utils.SafePaths
import java.io.File

/**
 * One mod folder as seen by the manager. [pkg] is null when the folder is broken (bad manifest,
 * unsafe file, hand-edited files); [error] then explains why and the mod can never be enabled.
 */
data class EjmodInstalled(
    val id: String,
    val enabled: Boolean,
    val pkg: EjmodPackage?,
    val error: String? = null
) {
    val manifest: EjmodManifest? get() = pkg?.manifest
    val name: String get() = manifest?.name ?: id
    val healthy: Boolean get() = pkg != null
}

/** Two enabled mods that cannot both take effect, e.g. two theme mods. */
data class EjmodConflict(val ids: List<String>, val reason: String)

/**
 * Installs, enables, disables and removes .ejmod packages under one folder:
 *
 * ```
 * launcher-mods/
 *   state.json          enabled flag per mod id
 *   <mod id>/           extracted mod (manifest.json, theme.json, hud.json, widgets/...)
 * ```
 *
 * The enabled state lives in state.json (atomic write: temp file + rename) so it survives a
 * restart. Every folder is re-validated when it is read: a mod whose files were edited by hand is
 * reported as broken instead of being trusted. No method throws for a broken mod; they return
 * errors or false.
 */
class EjmodManager(
    private val root: File,
    private val launcherVersion: String,
    private val limits: EjmodLimits = EjmodLimits.Default,
    private val clock: () -> Long = System::currentTimeMillis
) {

    /** Folder this manager works in (created on first install). */
    fun directory(): File = root

    /** Installed mods, sorted by display name with healthy ones first. Never throws. */
    @Synchronized
    fun listInstalled(): List<EjmodInstalled> {
        val state = readState()
        val folders = try {
            root.listFiles { file -> file.isDirectory && !file.name.startsWith(".") } ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }
        val out = ArrayList<EjmodInstalled>(folders.size)
        for (folder in folders.sortedBy { it.name }) {
            val id = folder.name
            val enabled = state.mods[id]?.enabled == true
            if (!ID.matches(id)) {
                out += EjmodInstalled(id, false, null, "Folder name is not a valid mod id")
                continue
            }
            val parsed = try {
                EjmodArchive.readDirectory(folder, launcherVersion, limits)
            } catch (t: Throwable) {
                invalid(EjmodError.NOT_FOUND, "Cannot read mod: ${t.message ?: t.javaClass.simpleName}")
            }
            when (parsed) {
                is EjmodResult.Ok -> {
                    val pkg = parsed.value
                    if (pkg.manifest.id != id) {
                        out += EjmodInstalled(id, false, null, "manifest id '${pkg.manifest.id}' does not match folder")
                    } else {
                        out += EjmodInstalled(id, enabled, pkg)
                    }
                }
                is EjmodResult.Invalid -> out += EjmodInstalled(id, false, null, parsed.error.message)
            }
        }
        return out.sortedWith(compareBy({ !it.healthy }, { it.name.lowercase() }, { it.id }))
    }

    /**
     * Validates and extracts [source] into its own folder. An already installed id is rejected
     * unless [replace] is true (the enabled flag is kept when replacing). The archive is unpacked
     * into a hidden staging folder first, so a failure never leaves a half-installed mod.
     */
    @Synchronized
    fun install(source: File, replace: Boolean = false): EjmodResult<EjmodInstalled> {
        val read = try {
            EjmodArchive.read(source, launcherVersion, limits)
        } catch (t: Throwable) {
            invalid(EjmodError.CORRUPT_ZIP, "Cannot read archive: ${t.message ?: t.javaClass.simpleName}")
        }
        val content = when (read) {
            is EjmodResult.Ok -> read.value
            is EjmodResult.Invalid -> return read
        }
        val id = content.pkg.manifest.id
        val target = folderOf(id) ?: return invalid(EjmodError.UNSAFE_ENTRY, "Unsafe mod id '$id'")
        if (target.exists() && !replace) {
            return invalid(EjmodError.DUPLICATE_ID, "Mod '$id' is already installed")
        }

        val staging = File(root, STAGING_PREFIX + System.nanoTime())
        return try {
            if (!staging.mkdirs()) {
                return invalid(EjmodError.INSTALL_FAILED, "Cannot create the staging folder")
            }
            for ((name, bytes) in content.files) {
                val dest = SafePaths.resolveInside(staging, name)
                    ?: return invalid(EjmodError.UNSAFE_ENTRY, "Unsafe entry '$name'")
                dest.parentFile?.mkdirs()
                dest.writeBytes(bytes)
            }
            if (target.exists() && !target.deleteRecursively()) {
                return invalid(EjmodError.INSTALL_FAILED, "Cannot replace the old mod folder")
            }
            if (!staging.renameTo(target)) {
                return invalid(EjmodError.INSTALL_FAILED, "Cannot move the mod into place")
            }
            val state = readState()
            val previous = state.mods[id]
            val entry = StateEntry(previous?.enabled ?: true, content.pkg.manifest.version, clock())
            state.mods[id] = entry
            if (!writeState(state)) {
                return invalid(EjmodError.INSTALL_FAILED, "Mod installed but the enabled state could not be saved")
            }
            EjmodResult.Ok(EjmodInstalled(id, entry.enabled, content.pkg))
        } catch (t: Throwable) {
            invalid(EjmodError.INSTALL_FAILED, "Cannot install mod: ${t.message ?: t.javaClass.simpleName}")
        } finally {
            try {
                if (staging.exists()) staging.deleteRecursively()
            } catch (_: Throwable) {
            }
        }
    }

    /** Removes the mod folder and its state. True when nothing is left. */
    @Synchronized
    fun uninstall(id: String): Boolean {
        val folder = folderOf(id) ?: return false
        val state = readState()
        val hadState = state.mods.remove(id) != null
        if (!folder.exists() && !hadState) return false
        val removed = try {
            !folder.exists() || folder.deleteRecursively()
        } catch (_: Throwable) {
            false
        }
        if (hadState) writeState(state)
        return removed
    }

    /** True when the mod exists, is healthy and the flag is saved. */
    @Synchronized
    fun enable(id: String): Boolean = setEnabled(id, true)

    @Synchronized
    fun disable(id: String): Boolean = setEnabled(id, false)

    @Synchronized
    fun isEnabled(id: String): Boolean = readState().mods[id]?.enabled == true

    /**
     * Conflicting enabled mods: two theme mods, or two mods with the same display name. The list
     * is informational; the runtime applies at most one theme.
     */
    @Synchronized
    fun conflicts(): List<EjmodConflict> {
        val enabled = listInstalled().filter { it.enabled && it.pkg != null }
        val out = ArrayList<EjmodConflict>()
        val themes = enabled.filter { it.pkg?.theme != null }
        if (themes.size > 1) {
            out += EjmodConflict(themes.map { it.id }, "More than one theme mod is enabled")
        }
        enabled.groupBy { it.name.lowercase() }
            .filterValues { it.size > 1 }
            .forEach { (_, mods) -> out += EjmodConflict(mods.map { it.id }, "Mods share the same name") }
        return out
    }

    private fun setEnabled(id: String, enabled: Boolean): Boolean {
        val folder = folderOf(id) ?: return false
        if (!folder.isDirectory) return false
        val state = readState()
        if (enabled) {
            // Broken folders stay disabled: enabling them would only fail later.
            val parsed = try {
                EjmodArchive.readDirectory(folder, launcherVersion, limits)
            } catch (_: Throwable) {
                null
            }
            val pkg = parsed?.valueOrNull() ?: return false
            state.mods[id] = StateEntry(true, pkg.manifest.version, state.mods[id]?.installedAt ?: clock())
        } else {
            val previous = state.mods[id] ?: return true
            state.mods[id] = previous.copy(enabled = false)
        }
        return writeState(state)
    }

    private fun folderOf(id: String): File? {
        if (!ID.matches(id)) return null
        return SafePaths.resolveInside(root, id)
    }

    // --- state.json -------------------------------------------------------------------------

    private data class StateEntry(val enabled: Boolean, val version: String, val installedAt: Long)

    private class State(val mods: LinkedHashMap<String, StateEntry>)

    private fun stateFile(): File = File(root, STATE_FILE)

    private fun readState(): State {
        val file = stateFile()
        if (!file.isFile || file.length() <= 0L || file.length() > MAX_STATE_BYTES) return State(LinkedHashMap())
        return try {
            val parsed = JsonParser.parseString(file.readText())
            if (!parsed.isJsonObject) return State(LinkedHashMap())
            val obj = parsed.asJsonObject
            if (obj.string("schema") != STATE_SCHEMA) return State(LinkedHashMap())
            if (obj.int("version") != STATE_VERSION) return State(LinkedHashMap())
            val modsObj = obj.get("mods")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return State(LinkedHashMap())
            val mods = LinkedHashMap<String, StateEntry>()
            for ((id, element) in modsObj.entrySet()) {
                if (id.length > MAX_ID_CHARS || !element.isJsonObject) continue
                val entry = element.asJsonObject
                mods[id] = StateEntry(
                    enabled = entry.stateBoolean("enabled") ?: false,
                    version = entry.string("version").orEmpty(),
                    installedAt = entry.stateLong("installedAt") ?: 0L
                )
            }
            State(mods)
        } catch (_: Exception) {
            // A corrupt state file only loses the enabled flags; the mod folders stay intact.
            State(LinkedHashMap())
        }
    }

    private fun writeState(state: State): Boolean = try {
        root.mkdirs()
        val mods = JsonObject()
        for ((id, entry) in state.mods) {
            mods.add(id, JsonObject().apply {
                addProperty("enabled", entry.enabled)
                addProperty("version", entry.version)
                addProperty("installedAt", entry.installedAt)
            })
        }
        val json = JsonObject().apply {
            addProperty("schema", STATE_SCHEMA)
            addProperty("version", STATE_VERSION)
            add("mods", mods)
        }
        val file = stateFile()
        val tmp = File(root, STATE_FILE + ".tmp")
        tmp.writeText(json.toString())
        if (file.exists() && !file.delete()) return false
        tmp.renameTo(file)
    } catch (_: Throwable) {
        false
    }

    private fun JsonObject.stateBoolean(key: String): Boolean? =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

    private fun JsonObject.stateLong(key: String): Long? =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asLong

    companion object {
        const val STATE_FILE = "state.json"
        const val STATE_SCHEMA = "ellenjoe-launcher-mods"
        const val STATE_VERSION = 1

        private const val STAGING_PREFIX = ".staging-"
        private const val MAX_STATE_BYTES = 512L * 1024
        private const val MAX_ID_CHARS = 96

        /** Same id rule as the manifest; kept here so a folder name can be checked alone. */
        private val ID = EjmodManifest.ID
    }
}
