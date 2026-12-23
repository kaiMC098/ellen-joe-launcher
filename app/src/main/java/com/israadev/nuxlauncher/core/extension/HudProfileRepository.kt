package com.israadev.nuxlauncher.core.extension

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * One element drawn on the in-game HUD (FPS counter, crosshair, a control button, ...).
 *
 * [kind] is free-form so a new widget does not require a model change; [properties] carries
 * widget-specific values as strings and is ignored by widgets that do not know a key.
 */
data class HudElement(
    val id: String = "",
    val kind: String = "",
    val enabled: Boolean = true,
    /** Anchor in percent of the screen: 0 = left/top, 100 = right/bottom. */
    val xPercent: Float = 0f,
    val yPercent: Float = 0f,
    /** Visual scale, [MIN_SCALE]..[MAX_SCALE]. */
    val scale: Float = 1f,
    val properties: Map<String, String> = emptyMap()
) {
    /** Problems that make this element unusable; an empty list means valid. */
    fun validate(): List<String> = buildList {
        if (!ID.matches(id)) add("id must match ${ID.pattern}")
        if (!KIND.matches(kind)) add("kind must match ${KIND.pattern}")
        if (xPercent !in 0f..100f) add("xPercent must be 0..100")
        if (yPercent !in 0f..100f) add("yPercent must be 0..100")
        if (scale !in MIN_SCALE..MAX_SCALE) add("scale must be $MIN_SCALE..$MAX_SCALE")
        if (properties.size > MAX_PROPERTIES) add("no more than $MAX_PROPERTIES properties")
    }

    internal fun toJsonObject(): JsonObject = JsonObject().apply {
        addProperty("id", id)
        addProperty("kind", kind)
        addProperty("enabled", enabled)
        addProperty("xPercent", xPercent)
        addProperty("yPercent", yPercent)
        addProperty("scale", scale)
        if (properties.isNotEmpty()) {
            val props = JsonObject()
            for ((key, value) in properties) props.addProperty(key, value)
            add("properties", props)
        }
    }

    companion object {
        const val MIN_SCALE = 0.25f
        const val MAX_SCALE = 4f
        const val MAX_PROPERTIES = 32

        /** Shared id rule for profiles and elements: no spaces, no path separators, bounded length. */
        val ID = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")

        /** Lower-case kind, optionally namespaced: "fps", "crosshair", "control:jump". */
        val KIND = Regex("^[a-z][a-z0-9:_-]{0,63}$")

        internal fun fromJsonObject(o: JsonObject): HudElement = HudElement(
            id = o.jsonString("id").orEmpty(),
            kind = o.jsonString("kind").orEmpty(),
            enabled = o.jsonBoolean("enabled") ?: true,
            xPercent = o.jsonFloat("xPercent") ?: 0f,
            yPercent = o.jsonFloat("yPercent") ?: 0f,
            scale = o.jsonFloat("scale") ?: 1f,
            properties = o.jsonStringMap("properties")
        )
    }
}

/**
 * A named HUD layout. [instanceId] is the owning instance, or null for a shared/global profile.
 * [elements] are unique by id (checked by [validate]).
 */
data class HudProfile(
    val id: String = "",
    val name: String = "",
    val instanceId: String? = null,
    val elements: List<HudElement> = emptyList(),
    /** Millis since epoch of the last save; set by the caller/store. */
    val updatedAt: Long = 0L
) {
    /** Problems that make this profile unusable; an empty list means valid. */
    fun validate(): List<String> = buildList {
        if (!HudElement.ID.matches(id)) add("id must match ${HudElement.ID.pattern}")
        if (name.isBlank()) add("name is blank")
        if (name.length > MAX_NAME) add("name is longer than $MAX_NAME")
        if (instanceId != null && !HudElement.ID.matches(instanceId)) add("instanceId is not a valid id")
        if (elements.size > MAX_ELEMENTS) add("no more than $MAX_ELEMENTS elements")
        val seen = HashSet<String>()
        for (element in elements) {
            if (!seen.add(element.id)) add("duplicate element id '${element.id}'")
            element.validate().forEach { add("element ${element.id}: $it") }
        }
    }

    fun toJson(): String = JsonObject().apply {
        addProperty("id", id)
        addProperty("name", name)
        instanceId?.let { addProperty("instanceId", it) }
        addProperty("updatedAt", updatedAt)
        val array = JsonArray()
        for (element in elements) array.add(element.toJsonObject())
        add("elements", array)
    }.toString()

    companion object {
        const val MAX_NAME = 48
        const val MAX_ELEMENTS = 100

        /** Parses then validates; null when the JSON is malformed or the profile is invalid. */
        fun fromJson(json: String?): HudProfile? {
            val o = ExtensionJson.parseObject(json) ?: return null
            val elements = o.get("elements")
                ?.takeIf { it.isJsonArray }
                ?.asJsonArray
                ?.mapNotNull { if (it.isJsonObject) HudElement.fromJsonObject(it.asJsonObject) else null }
                .orEmpty()
            return HudProfile(
                id = o.jsonString("id").orEmpty(),
                name = o.jsonString("name").orEmpty(),
                instanceId = o.jsonString("instanceId"),
                elements = elements,
                updatedAt = o.jsonLong("updatedAt") ?: 0L
            ).takeIf { it.validate().isEmpty() }
        }
    }
}

/**
 * Extension point for HUD profile storage, grouped per instance. An [instanceId] of "" is the
 * global group used when no instance is selected.
 *
 * Implementations may be file-backed in the app; the interface stays small on purpose so a
 * JSON store, a plugin-provided store or the in-memory default are interchangeable.
 */
interface HudProfileRepository {
    /** Profiles of [instanceId], sorted by name. Never null. */
    fun list(instanceId: String): List<HudProfile>

    /** Inserts or replaces by id. False when [HudProfile.validate] reports problems. */
    fun save(profile: HudProfile): Boolean

    /** True when a profile was removed. */
    fun delete(instanceId: String, profileId: String): Boolean
}

/**
 * Default in-memory implementation: a fallback before the file-backed store exists, and a fake
 * for tests. Thread-safe; profiles are returned sorted by name.
 */
class InMemoryHudProfileRepository : HudProfileRepository {
    private val groups = HashMap<String, LinkedHashMap<String, HudProfile>>()

    @Synchronized
    override fun list(instanceId: String): List<HudProfile> =
        groups[instanceId]?.values?.sortedBy { it.name.lowercase() }.orEmpty()

    @Synchronized
    override fun save(profile: HudProfile): Boolean {
        if (profile.validate().isNotEmpty()) return false
        groups.getOrPut(profile.instanceId.orEmpty()) { LinkedHashMap() }[profile.id] = profile
        return true
    }

    @Synchronized
    override fun delete(instanceId: String, profileId: String): Boolean =
        groups[instanceId]?.remove(profileId) != null
}
