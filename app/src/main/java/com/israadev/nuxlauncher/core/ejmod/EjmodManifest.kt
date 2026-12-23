package com.israadev.nuxlauncher.core.ejmod

import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Permissions an .ejmod can request. Every permission is a *safe* launcher capability: none of
 * them runs code from the mod. A mod that asks for anything else is rejected.
 */
object EjmodPermissions {
    /** Read theme.json and apply its colors through the launcher accent settings. */
    const val THEME = "theme"

    /** Read hud.json and add its widgets to the HUD element catalog. */
    const val HUD_WIDGETS = "hud.widgets"

    val ALL: Set<String> = linkedSetOf(THEME, HUD_WIDGETS)
}

/**
 * manifest.json of an .ejmod, apiVersion 1.
 *
 * Parsing is field by field with type checks (not Gson reflection): a mod file is untrusted input,
 * so a wrong type behaves like a missing field and validation reports it instead of crashing.
 */
data class EjmodManifest(
    val apiVersion: Int = 0,
    val id: String = "",
    val name: String = "",
    val version: String = "",
    val minLauncherVersion: String = "",
    val author: String = "",
    val description: String = "",
    val permissions: List<String> = emptyList()
) {
    /** Problems that make this manifest unusable; an empty list means valid. */
    fun validate(): List<String> = buildList {
        if (apiVersion !in SUPPORTED_API_VERSIONS) {
            add("apiVersion must be one of ${SUPPORTED_API_VERSIONS.sorted()}")
        }
        if (!ID.matches(id)) add("id must match ${ID.pattern}")
        if (id.length > MAX_ID) add("id is longer than $MAX_ID")
        if (name.isBlank()) add("name is blank")
        if (name.length > MAX_NAME) add("name is longer than $MAX_NAME")
        if (!VERSION.matches(version)) add("version must look like 1.0.0")
        if (minLauncherVersion.isBlank()) {
            add("minLauncherVersion is blank")
        } else if (!VERSION.matches(minLauncherVersion)) {
            add("minLauncherVersion must look like 1.0.0")
        }
        if (author.isBlank()) add("author is blank")
        if (author.length > MAX_AUTHOR) add("author is longer than $MAX_AUTHOR")
        if (description.length > MAX_DESCRIPTION) add("description is longer than $MAX_DESCRIPTION")
        if (permissions.size > MAX_PERMISSIONS) add("no more than $MAX_PERMISSIONS permissions")
        val seen = HashSet<String>()
        for (permission in permissions) {
            if (!EjmodPermissions.ALL.contains(permission)) add("unknown permission '$permission'")
            if (!seen.add(permission)) add("duplicate permission '$permission'")
        }
    }

    fun hasPermission(permission: String): Boolean = permission in permissions

    companion object {
        /** Version of the .ejmod schema this launcher understands. */
        const val API_VERSION = 1
        val SUPPORTED_API_VERSIONS = setOf(API_VERSION)

        const val MAX_NAME = 64
        const val MAX_ID = 96
        const val MAX_AUTHOR = 64
        const val MAX_DESCRIPTION = 240
        const val MAX_PERMISSIONS = 16

        /** Lower-case reverse-domain id, same shape plugins use: "com.example.ellen-theme". */
        val ID = Regex("^[a-z][a-z0-9]*(\\.[a-z0-9][a-z0-9_-]*){1,4}$")

        /** Numeric release with an optional pre-release/build suffix: "1.0.0", "1.2.0-rc1". */
        val VERSION = Regex("^\\d+(\\.\\d+){0,3}(-[0-9A-Za-z.]{1,16})?$")

        /** Manifest keys a v1 reader understands. Unknown keys are ignored for forward compatibility. */
        const val KEY_API_VERSION = "apiVersion"
        const val KEY_ID = "id"
        const val KEY_NAME = "name"
        const val KEY_VERSION = "version"
        const val KEY_MIN_LAUNCHER = "minLauncherVersion"
        const val KEY_AUTHOR = "author"
        const val KEY_DESCRIPTION = "description"
        const val KEY_PERMISSIONS = "permissions"

        /**
         * Parses manifest JSON. Null when it is not an object or a required field has the wrong
         * JSON type; range and format problems are left to [validate].
         */
        fun fromJson(json: String?): EjmodManifest? {
            val obj = parseObject(json) ?: return null
            val permissionsEl = obj.get(KEY_PERMISSIONS) ?: return null
            if (!permissionsEl.isJsonArray) return null
            val permissions = ArrayList<String>()
            for (element in permissionsEl.asJsonArray) {
                if (!element.isJsonPrimitive || !element.asJsonPrimitive.isString) return null
                permissions.add(element.asString)
            }
            return EjmodManifest(
                apiVersion = obj.int(KEY_API_VERSION) ?: 0,
                id = obj.string(KEY_ID).orEmpty(),
                name = obj.string(KEY_NAME).orEmpty(),
                version = obj.string(KEY_VERSION).orEmpty(),
                minLauncherVersion = obj.string(KEY_MIN_LAUNCHER).orEmpty(),
                author = obj.string(KEY_AUTHOR).orEmpty(),
                description = obj.string(KEY_DESCRIPTION).orEmpty(),
                permissions = permissions
            )
        }
    }
}

/**
 * theme.json: the accent preset an .ejmod applies. Colors are plain hex so the core stays free of
 * Compose; the UI layer converts them with the existing AmberUi accent helpers.
 */
data class EjmodThemePreset(
    /** Main accent color, six hex digits without '#'. */
    val accentHex: String = "",
    /** Optional second color: when set the accent becomes a horizontal gradient. */
    val accentEndHex: String? = null,
    /** Optional UI tint (0..359) and strength (0..100), applied through AmberUi.setTint. */
    val tintHue: Int? = null,
    val tintTone: Int? = null,
    /** Optional mode: dark, amoled, light or custom. */
    val themeMode: String? = null
) {
    fun validate(): List<String> = buildList {
        if (!HEX.matches(accentHex)) add("accent must be six hex digits")
        if (accentEndHex != null && !HEX.matches(accentEndHex)) add("accentEnd must be six hex digits")
        if (tintHue != null && tintHue !in 0..359) add("tintHue must be 0..359")
        if (tintTone != null && tintTone !in 0..100) add("tintTone must be 0..100")
        if (tintHue == null && tintTone != null) add("tintTone needs tintHue")
        if (themeMode != null && themeMode !in THEME_MODES) add("themeMode must be one of ${THEME_MODES.sorted()}")
    }

    companion object {
        val HEX = Regex("^[0-9A-Fa-f]{6}$")
        val THEME_MODES = setOf("dark", "amoled", "light", "custom")

        fun fromJson(json: String?): EjmodThemePreset? {
            val obj = parseObject(json) ?: return null
            return EjmodThemePreset(
                accentHex = obj.string("accent")?.trim()?.removePrefix("#") ?: return null,
                accentEndHex = obj.string("accentEnd")?.trim()?.removePrefix("#"),
                tintHue = obj.int("tintHue"),
                tintTone = obj.int("tintTone"),
                themeMode = obj.string("themeMode")?.trim()?.lowercase()
            )
        }
    }
}

/**
 * One widget a mod offers to the HUD catalog.
 *
 * [kind] is limited to the v1 safe set: fps, cps, text and a quick command button. `command` is
 * only stored as a property for the HUD button; the mod SDK itself never executes it.
 */
data class EjmodHudWidget(
    val id: String = "",
    val label: String = "",
    val kind: String = "",
    val description: String = "",
    val xPercent: Float = 50f,
    val yPercent: Float = 50f,
    val properties: Map<String, String> = emptyMap()
) {
    fun validate(): List<String> = buildList {
        if (!ID.matches(id)) add("id must match ${ID.pattern}")
        if (label.isBlank()) add("label is blank")
        if (label.length > MAX_LABEL) add("label is longer than $MAX_LABEL")
        if (kind !in KINDS) add("kind must be one of ${KINDS.sorted()}")
        if (description.length > MAX_DESCRIPTION) add("description is longer than $MAX_DESCRIPTION")
        if (xPercent !in 0f..100f) add("xPercent must be 0..100")
        if (yPercent !in 0f..100f) add("yPercent must be 0..100")
        if (properties.size > MAX_PROPERTIES) add("no more than $MAX_PROPERTIES properties")
        for ((key, value) in properties) {
            if (!PROPERTY_KEY.matches(key)) add("property key '$key' is invalid")
            if (value.length > MAX_PROPERTY_VALUE) add("property '$key' is longer than $MAX_PROPERTY_VALUE")
        }
        if (kind == ACTION_COMMAND && properties[PROP_COMMAND].isNullOrBlank()) {
            add("$ACTION_COMMAND widgets need a '$PROP_COMMAND' property")
        }
    }

    companion object {
        const val FPS = "fps"
        const val CPS = "cps"
        const val TEXT = "text"
        const val ACTION_COMMAND = "action:command"
        val KINDS = linkedSetOf(FPS, CPS, TEXT, ACTION_COMMAND)

        const val PROP_TEXT = "text"
        const val PROP_COMMAND = "command"
        const val PROP_ACTION = "action"
        const val PROP_BASE_KIND = "baseKind"
        const val PROP_MOD_ID = "mod"

        const val MAX_WIDGETS = 32
        const val MAX_LABEL = 48
        const val MAX_DESCRIPTION = 160
        const val MAX_PROPERTIES = 8
        const val MAX_PROPERTY_VALUE = 120

        val ID = Regex("^[a-z][a-z0-9._-]{0,23}$")
        val PROPERTY_KEY = Regex("^[a-z][a-z0-9._-]{0,23}$")

        fun fromJsonObject(obj: JsonObject): EjmodHudWidget = EjmodHudWidget(
            id = obj.string("id").orEmpty(),
            label = obj.string("label").orEmpty(),
            kind = obj.string("kind").orEmpty(),
            description = obj.string("description").orEmpty(),
            xPercent = obj.float("xPercent") ?: 50f,
            yPercent = obj.float("yPercent") ?: 50f,
            properties = obj.stringMap("properties")
        )
    }
}

/** hud.json: a list of widget entries. */
data class EjmodHudConfig(val widgets: List<EjmodHudWidget> = emptyList()) {
    fun validate(): List<String> = buildList {
        if (widgets.size > EjmodHudWidget.MAX_WIDGETS) add("no more than ${EjmodHudWidget.MAX_WIDGETS} widgets")
        val seen = HashSet<String>()
        for (widget in widgets) {
            if (!seen.add(widget.id)) add("duplicate widget id '${widget.id}'")
            widget.validate().forEach { add("widget ${widget.id}: $it") }
        }
    }

    companion object {
        fun fromJson(json: String?): EjmodHudConfig? {
            val obj = parseObject(json) ?: return null
            val array = obj.get("widgets")?.takeIf { it.isJsonArray } ?: return null
            val widgets = ArrayList<EjmodHudWidget>(array.asJsonArray.size())
            for (element in array.asJsonArray) {
                if (!element.isJsonObject) return null
                widgets.add(EjmodHudWidget.fromJsonObject(element.asJsonObject))
            }
            return EjmodHudConfig(widgets)
        }
    }
}

/** A parsed, validated mod: manifest plus the resources its permissions allow. */
data class EjmodPackage(
    val manifest: EjmodManifest,
    val theme: EjmodThemePreset? = null,
    val hud: EjmodHudConfig? = null,
    /** Extra non-code files (widgets/...), kept for future capabilities. */
    val assets: Map<String, ByteArray> = emptyMap()
) {
    val widgets: List<EjmodHudWidget> get() = hud?.widgets.orEmpty()
}

// ---------------------------------------------------------------------------------------------
// JSON helpers (same tolerant style as the extension models)
// ---------------------------------------------------------------------------------------------

internal fun parseObject(json: String?): JsonObject? = try {
    val root = JsonParser.parseString(json.orEmpty())
    if (root.isJsonObject) root.asJsonObject else null
} catch (_: Exception) {
    null
}

internal fun JsonObject.string(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

internal fun JsonObject.int(key: String): Int? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt

internal fun JsonObject.float(key: String): Float? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asFloat

internal fun JsonObject.stringMap(key: String): Map<String, String> {
    val obj = get(key)?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyMap()
    val out = LinkedHashMap<String, String>()
    for ((k, v) in obj.entrySet()) {
        if (v.isJsonPrimitive && v.asJsonPrimitive.isString) out[k] = v.asString
    }
    return out
}
