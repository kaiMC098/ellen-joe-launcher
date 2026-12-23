package com.israadev.nuxlauncher.core.extension

import com.google.gson.JsonObject

/**
 * What the launcher knows about an installed launcher plugin before loading it.
 *
 * Discovery only reads descriptors; [entryPoint] is loaded after
 * [LauncherPluginHost.enable], never during discovery.
 */
data class LauncherPluginDescriptor(
    val id: String = "",
    val name: String = "",
    val version: String = "",
    /** Version of the host API this plugin was built against. */
    val apiVersion: Int = LauncherPluginHost.API_VERSION,
    /** Fully qualified class name implementing the plugin entry point. */
    val entryPoint: String = "",
    val enabledByDefault: Boolean = false
) {
    /** Problems that make this descriptor unusable; an empty list means valid. */
    fun validate(): List<String> = buildList {
        if (!ID.matches(id)) add("id must match ${ID.pattern}")
        if (name.isBlank()) add("name is blank")
        if (name.length > MAX_NAME) add("name is longer than $MAX_NAME")
        if (version.isBlank()) add("version is blank")
        if (version.length > MAX_VERSION) add("version is longer than $MAX_VERSION")
        if (apiVersion <= 0) add("apiVersion must be positive")
        if (!ENTRY_POINT.matches(entryPoint)) add("entryPoint must be a fully qualified class name")
    }

    /** Plugins built for another API version are listed but cannot be enabled. */
    fun isCompatibleWith(hostApiVersion: Int = LauncherPluginHost.API_VERSION): Boolean =
        apiVersion == hostApiVersion

    fun toJson(): String = JsonObject().apply {
        addProperty("id", id)
        addProperty("name", name)
        addProperty("version", version)
        addProperty("apiVersion", apiVersion)
        addProperty("entryPoint", entryPoint)
        addProperty("enabledByDefault", enabledByDefault)
    }.toString()

    companion object {
        const val MAX_NAME = 64
        const val MAX_VERSION = 32

        /** Lower-case reverse-domain style id: "com.example.my-plugin". */
        val ID = Regex("^[a-z][a-z0-9]*(\\.[a-z0-9][a-z0-9_-]*){1,4}$")

        /** At least one package segment, then the class: "com.example.MyPlugin". */
        val ENTRY_POINT = Regex("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+$")

        /** Parses then validates; null when the JSON is malformed or the descriptor is invalid. */
        fun fromJson(json: String?): LauncherPluginDescriptor? {
            val o = ExtensionJson.parseObject(json) ?: return null
            return LauncherPluginDescriptor(
                id = o.jsonString("id").orEmpty(),
                name = o.jsonString("name").orEmpty(),
                version = o.jsonString("version").orEmpty(),
                apiVersion = o.jsonInt("apiVersion") ?: LauncherPluginHost.API_VERSION,
                entryPoint = o.jsonString("entryPoint").orEmpty(),
                enabledByDefault = o.jsonBoolean("enabledByDefault") ?: false
            ).takeIf { it.validate().isEmpty() }
        }
    }
}

/**
 * Extension point for launcher plugins: discovers installed plugin descriptors and tracks
 * which ones are enabled.
 *
 * This interface only covers discovery and the enabled state. Loading plugin code, UI panels
 * and permissions are deliberately left to later phases; nothing here touches the JNI bridge
 * or the update mechanism.
 */
interface LauncherPluginHost {
    /** Valid descriptors found in the plugin directory, sorted by display name. */
    fun discover(): List<LauncherPluginDescriptor>

    fun isEnabled(pluginId: String): Boolean

    /** Enables a known, compatible plugin. True when it is enabled afterwards. */
    fun enable(pluginId: String): Boolean

    /** Disables a known plugin. True when it is disabled afterwards; unknown ids are false. */
    fun disable(pluginId: String): Boolean

    companion object {
        /** Bumped when a breaking change is made to the plugin-facing API. */
        const val API_VERSION = 1
    }
}

/**
 * Default host backed by a fixed descriptor list: discovery is just a validity filter and the
 * enabled state lives in memory. A file-backed host can replace it without changing callers.
 */
class InMemoryLauncherPluginHost(
    plugins: List<LauncherPluginDescriptor> = emptyList()
) : LauncherPluginHost {
    private val descriptors: Map<String, LauncherPluginDescriptor>
    private val enabled = HashMap<String, Boolean>()

    init {
        val valid = plugins.filter { it.validate().isEmpty() }
        descriptors = valid.associateBy { it.id }
        for (plugin in valid) enabled[plugin.id] = plugin.enabledByDefault
    }

    @Synchronized
    override fun discover(): List<LauncherPluginDescriptor> =
        descriptors.values.sortedBy { it.name.lowercase() }

    @Synchronized
    override fun isEnabled(pluginId: String): Boolean = enabled[pluginId] == true

    @Synchronized
    override fun enable(pluginId: String): Boolean {
        val descriptor = descriptors[pluginId] ?: return false
        if (!descriptor.isCompatibleWith()) return false
        enabled[pluginId] = true
        return true
    }

    @Synchronized
    override fun disable(pluginId: String): Boolean {
        if (pluginId !in descriptors) return false
        enabled[pluginId] = false
        return true
    }
}
