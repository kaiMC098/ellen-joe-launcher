package com.israadev.nuxlauncher.core.extension

import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Small JSON helpers shared by the extension models.
 *
 * Extension files can come from other launchers or plugins, so they are read field by field
 * with type checks instead of Gson reflection: a wrong type is treated as a missing field and
 * the model then fails validation instead of crashing. Gson is already a dependency of the app,
 * so no new library is added.
 */
internal object ExtensionJson {

    /** Parses [json] as an object; null when it is empty, malformed or not an object. */
    fun parseObject(json: String?): JsonObject? = try {
        val root = JsonParser.parseString(json.orEmpty())
        if (root.isJsonObject) root.asJsonObject else null
    } catch (_: Exception) {
        null
    }
}

/** String field, or null when absent or of another type. */
internal fun JsonObject.jsonString(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

/** Long field, or null when absent or of another type. */
internal fun JsonObject.jsonLong(key: String): Long? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asLong

/** Int field, or null when absent or of another type. */
internal fun JsonObject.jsonInt(key: String): Int? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt

/** Boolean field, or null when absent or of another type. */
internal fun JsonObject.jsonBoolean(key: String): Boolean? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

/** Float field, or null when absent or of another type. */
internal fun JsonObject.jsonFloat(key: String): Float? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asFloat

/** Object of string values (e.g. free-form properties); entries of other types are skipped. */
internal fun JsonObject.jsonStringMap(key: String): Map<String, String> {
    val obj = get(key)?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyMap()
    val out = LinkedHashMap<String, String>()
    for ((k, v) in obj.entrySet()) {
        if (v.isJsonPrimitive && v.asJsonPrimitive.isString) out[k] = v.asString
    }
    return out
}
