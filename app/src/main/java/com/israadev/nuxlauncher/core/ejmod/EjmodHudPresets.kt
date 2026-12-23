package com.israadev.nuxlauncher.core.ejmod

import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.hud.HudElementPreset

/**
 * Turns mod widget entries into HUD catalog presets.
 *
 * The catalog kind is namespaced per mod ("mod:<tag>:<widget>") so two mods can both offer a
 * "text" widget without one shadowing the other. The original widget kind and the mod id travel in
 * [HudElement.properties], which the HUD editor already displays and a future renderer can read.
 */
object EjmodHudPresets {

    fun presetsFor(modId: String, widgets: List<EjmodHudWidget>): List<HudElementPreset> =
        widgets.mapNotNull { widget ->
            val kind = elementKind(modId, widget.id)
            if (!HudElement.KIND.matches(kind)) return@mapNotNull null
            HudElementPreset(
                kind = kind,
                label = widget.label,
                description = widget.description,
                properties = buildMap {
                    putAll(widget.properties)
                    put(EjmodHudWidget.PROP_BASE_KIND, widget.kind)
                    put(EjmodHudWidget.PROP_MOD_ID, modId)
                },
                xPercent = widget.xPercent,
                yPercent = widget.yPercent
            )
        }

    /**
     * Stable namespaced kind that fits [HudElement.KIND] (max 64 chars). The short hash keeps it
     * unique even when two long ids sanitize to the same prefix.
     */
    fun elementKind(modId: String, widgetId: String): String {
        val tag = modId.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(16)
            .ifBlank { "mod" }
        val hash = Integer.toHexString(modId.hashCode()).take(6)
        return "mod:${tag}_$hash:${widgetId.take(24)}".take(64)
    }
}
