package com.israadev.nuxlauncher.core.extension

import com.google.gson.JsonObject
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Type of content that can be imported into an instance.
 *
 * [id] is the stable value written to JSON: never rename an existing id, add a new one instead.
 */
enum class ContentKind(val id: String) {
    MOD("mod"),
    RESOURCE_PACK("resourcepack"),
    SHADER_PACK("shaderpack"),
    DATAPACK("datapack"),
    WORLD("world"),
    MODPACK("modpack"),
    UNKNOWN("unknown");

    companion object {
        /** Case-insensitive lookup; unknown or empty ids become [UNKNOWN]. */
        fun fromId(id: String?): ContentKind =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

/**
 * One content file (or bundle) on its way into an instance.
 *
 * [source] is an opaque location: an absolute path or a `content://` / `file://` URI. This model
 * never opens it, which keeps the extension layer pure Kotlin and testable on the JVM.
 */
data class ContentItem(
    val kind: ContentKind = ContentKind.UNKNOWN,
    val displayName: String = "",
    val source: String = "",
    /** File size when already known, -1 otherwise. */
    val sizeBytes: Long = -1L,
    /** SHA-1 when the caller already computed it; validated as 40 hex characters. */
    val sha1: String? = null
) {
    /** Problems that make this item unusable; an empty list means valid. */
    fun validate(): List<String> = buildList {
        if (displayName.isBlank()) add("displayName is blank")
        if (displayName.length > MAX_NAME) add("displayName is longer than $MAX_NAME")
        if (source.isBlank()) add("source is blank")
        if (sizeBytes < -1L) add("sizeBytes must be -1 or positive")
        val hash = sha1?.trim().orEmpty()
        if (hash.isNotEmpty() && !SHA1.matches(hash)) add("sha1 must be 40 hex characters")
    }

    fun toJson(): String = JsonObject().apply {
        addProperty("kind", kind.id)
        addProperty("displayName", displayName)
        addProperty("source", source)
        addProperty("sizeBytes", sizeBytes)
        if (!sha1.isNullOrBlank()) addProperty("sha1", sha1)
    }.toString()

    companion object {
        const val MAX_NAME = 128
        private val SHA1 = Regex("^[0-9a-fA-F]{40}$")

        /** Parses then validates; null when the JSON is malformed or the item is invalid. */
        fun fromJson(json: String?): ContentItem? {
            val o = ExtensionJson.parseObject(json) ?: return null
            return ContentItem(
                kind = ContentKind.fromId(o.jsonString("kind")),
                displayName = o.jsonString("displayName").orEmpty(),
                source = o.jsonString("source").orEmpty(),
                sizeBytes = o.jsonLong("sizeBytes") ?: -1L,
                sha1 = o.jsonString("sha1")
            ).takeIf { it.validate().isEmpty() }
        }
    }
}

/** Outcome of importing one [ContentItem]. */
sealed interface ContentImportResult {
    /** The item was installed at [targetPath]. */
    data class Imported(val targetPath: String) : ContentImportResult

    /** Nothing to do (already installed, unsupported variant, no handler). */
    data class Skipped(val reason: String) : ContentImportResult

    /** The import failed; [message] is safe to show to the user. */
    data class Failed(val message: String) : ContentImportResult
}

/**
 * Extension point for the content pipeline: one handler per content type or file format
 * (jar mods, resource packs, shader packs, worlds, modpacks, ...).
 *
 * Handlers must stay independent of the Android UI: the launcher calls them from a background
 * thread. [canHandle] has to be cheap and must not touch the disk; [import] does the real work.
 */
interface ContentItemHandler {
    /** Stable unique id (e.g. "jar-mod"). Registering the same id replaces the old handler. */
    val id: String

    /** True when this handler understands [item]. Called often: keep it cheap. */
    fun canHandle(item: ContentItem): Boolean

    /**
     * Imports [item] into the instance [instanceId]. Blocking (file I/O): call it off the main
     * thread. Return [ContentImportResult.Failed] instead of throwing.
     */
    fun import(item: ContentItem, instanceId: String): ContentImportResult
}

/**
 * Ordered list of [ContentItemHandler]s: the first registered handler that can handle an item
 * wins. Registering a handler whose [ContentItemHandler.id] already exists replaces it in
 * place, so a plugin can override a built-in handler without changing other priorities.
 */
class ContentItemHandlerRegistry(handlers: List<ContentItemHandler> = emptyList()) {
    private val handlers = CopyOnWriteArrayList<ContentItemHandler>()

    init {
        handlers.forEach(::register)
    }

    fun register(handler: ContentItemHandler) {
        val index = handlers.indexOfFirst { it.id == handler.id }
        if (index >= 0) handlers.set(index, handler) else handlers.add(handler)
    }

    fun unregister(id: String): Boolean = handlers.removeIf { it.id == id }

    fun all(): List<ContentItemHandler> = handlers.toList()

    fun find(item: ContentItem): ContentItemHandler? = handlers.firstOrNull { it.canHandle(item) }

    /** Imports through the first matching handler, or [ContentImportResult.Skipped] when none matches. */
    fun import(item: ContentItem, instanceId: String): ContentImportResult =
        find(item)?.import(item, instanceId)
            ?: ContentImportResult.Skipped("no handler for ${item.kind.id}")
}
