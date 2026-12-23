package com.israadev.nuxlauncher.core.ejmod

/** Where a runtime log line goes; the app wires this to LauncherLog. */
enum class EjmodLogLevel { INFO, WARN, ERROR }

/** Minimal logging seam so the pure core does not depend on Android or LauncherLog. */
fun interface EjmodLogger {
    fun log(level: EjmodLogLevel, message: String, error: Throwable?)

    companion object {
        val None = EjmodLogger { _, _, _ -> }
    }
}

/**
 * What the launcher does with an enabled mod. Kept as an interface so the core stays pure:
 * the app applies themes through AmberUi and registers HUD widgets in the catalog; tests use a fake.
 */
interface EjmodEffectSink {
    fun applyTheme(modId: String, theme: EjmodThemePreset)
    fun clearTheme()
    fun setHudWidgets(modId: String, widgets: List<EjmodHudWidget>)
    fun clearHudWidgets()
}

/** What [EjmodRuntime.prepare] decided, applied later by [EjmodRuntime.apply]. */
data class EjmodPlan(
    /** The one theme that may be applied (first enabled mod by folder order). */
    val theme: Pair<String, EjmodThemePreset>? = null,
    val hud: List<Pair<String, List<EjmodHudWidget>>> = emptyList(),
    val conflicts: List<EjmodConflict> = emptyList(),
    /** Mods that were switched off during prepare because they could not be read. */
    val disabled: List<String> = emptyList()
)

/**
 * Applies enabled .ejmods on top of the launcher.
 *
 * [prepare] reads the mod folders (IO thread) and auto-disables broken mods. [apply] only touches
 * the UI-side sink (main thread). Each step is wrapped in try-catch: if a mod's theme or widgets
 * fail, that mod is disabled and logged and the launcher keeps running.
 */
class EjmodRuntime(
    private val manager: EjmodManager,
    private val sink: EjmodEffectSink,
    private val logger: EjmodLogger = EjmodLogger.None
) {

    fun prepare(): EjmodPlan {
        val installed = try {
            manager.listInstalled()
        } catch (t: Throwable) {
            logger.log(EjmodLogLevel.ERROR, "Cannot list launcher mods", t)
            return EjmodPlan()
        }
        val disabled = ArrayList<String>()
        val themes = ArrayList<Pair<String, EjmodThemePreset>>()
        val hud = ArrayList<Pair<String, List<EjmodHudWidget>>>()

        for (mod in installed) {
            val pkg = mod.pkg
            if (pkg == null) {
                // A broken folder is listed as disabled; the saved flag says whether it needs
                // to be switched off (and logged) or was already off.
                if (manager.isEnabled(mod.id)) {
                    disableQuietly(mod.id)
                    disabled += mod.id
                    logger.log(
                        EjmodLogLevel.ERROR,
                        "Launcher mod '${mod.id}' is broken and was disabled: ${mod.error ?: "unknown error"}",
                        null
                    )
                }
                continue
            }
            if (!mod.enabled) continue
            pkg.theme?.let { themes += mod.id to it }
            if (pkg.widgets.isNotEmpty()) hud += mod.id to pkg.widgets
        }

        val conflicts = ArrayList<EjmodConflict>()
        if (themes.size > 1) {
            conflicts += EjmodConflict(themes.map { it.first }, "More than one theme mod is enabled")
            logger.log(
                EjmodLogLevel.WARN,
                "Only the theme of '${themes.first().first}' is applied; also enabled: " +
                    themes.drop(1).joinToString { it.first },
                null
            )
        }
        try {
            for (conflict in manager.conflicts()) {
                if (conflicts.none { it.ids.toSet() == conflict.ids.toSet() }) conflicts += conflict
            }
        } catch (t: Throwable) {
            logger.log(EjmodLogLevel.WARN, "Cannot check mod conflicts", t)
        }

        return EjmodPlan(
            theme = themes.firstOrNull(),
            hud = hud,
            conflicts = conflicts,
            disabled = disabled
        )
    }

    fun apply(plan: EjmodPlan) {
        try {
            sink.clearTheme()
        } catch (t: Throwable) {
            logger.log(EjmodLogLevel.WARN, "Cannot reset the launcher theme", t)
        }
        try {
            sink.clearHudWidgets()
        } catch (t: Throwable) {
            logger.log(EjmodLogLevel.WARN, "Cannot reset HUD widgets", t)
        }

        val theme = plan.theme
        if (theme != null) {
            try {
                sink.applyTheme(theme.first, theme.second)
            } catch (t: Throwable) {
                disableQuietly(theme.first)
                logger.log(EjmodLogLevel.ERROR, "Theme of '${theme.first}' failed; mod disabled", t)
                try {
                    sink.clearTheme()
                } catch (_: Throwable) {
                }
            }
        }

        for ((id, widgets) in plan.hud) {
            // A failed theme may have disabled this mod just above.
            if (!manager.isEnabled(id)) continue
            try {
                sink.setHudWidgets(id, widgets)
            } catch (t: Throwable) {
                disableQuietly(id)
                logger.log(EjmodLogLevel.ERROR, "HUD widgets of '$id' failed; mod disabled", t)
            }
        }
    }

    /** Prepare + apply in one call, for callers already on the right thread. */
    fun refresh(): EjmodPlan {
        val plan = prepare()
        apply(plan)
        return plan
    }

    private fun disableQuietly(id: String) {
        try {
            manager.disable(id)
        } catch (t: Throwable) {
            logger.log(EjmodLogLevel.WARN, "Cannot disable launcher mod '$id'", t)
        }
    }
}
