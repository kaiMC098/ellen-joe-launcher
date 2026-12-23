package com.israadev.nuxlauncher.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.israadev.nuxlauncher.BuildConfig
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.ejmod.EjmodEffectSink
import com.israadev.nuxlauncher.core.ejmod.EjmodHudPresets
import com.israadev.nuxlauncher.core.ejmod.EjmodHudWidget
import com.israadev.nuxlauncher.core.ejmod.EjmodLogLevel
import com.israadev.nuxlauncher.core.ejmod.EjmodLogger
import com.israadev.nuxlauncher.core.ejmod.EjmodManager
import com.israadev.nuxlauncher.core.ejmod.EjmodPlan
import com.israadev.nuxlauncher.core.ejmod.EjmodRuntime
import com.israadev.nuxlauncher.core.ejmod.EjmodThemePreset
import com.israadev.nuxlauncher.core.hud.HudElementCatalog
import com.israadev.nuxlauncher.core.hud.HudElementPreset
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.core.storage.DataLocation
import java.io.File

private const val EJMOD_HUD_OWNER = "ejmod"

/**
 * App-side glue for .ejmod launcher mods: where the mod folder lives, how effects reach the UI and
 * how problems are logged.
 *
 * Themes are applied in memory through [AmberUi] (the same accent mechanism Settings uses) and are
 * NOT written to settings.json: disabling the mod restores the user's saved accent. HUD widgets are
 * registered in [HudElementCatalog] under one owner so disabling a mod removes exactly its entries.
 * Nothing here runs code from a mod.
 */
object EjmodHost {

    private const val TAG = "LauncherMods"
    private const val MODS_FOLDER = "launcher-mods"

    private val logger = EjmodLogger { level, message, error ->
        when (level) {
            EjmodLogLevel.ERROR -> LauncherLog.e(TAG, message, error)
            EjmodLogLevel.WARN -> LauncherLog.w(TAG, message, error)
            EjmodLogLevel.INFO -> LauncherLog.i(TAG, message)
        }
    }

    private val sink = AmberEjmodSink()

    fun manager(context: Context): EjmodManager = EjmodManager(
        root = File(DataLocation.root(context), MODS_FOLDER),
        launcherVersion = BuildConfig.VERSION_NAME
    )

    /** IO thread: reads enabled mods, auto-disabling broken ones. Does not touch the UI. */
    fun prepare(context: Context): EjmodPlan =
        EjmodRuntime(manager(context), sink, logger).prepare()

    /** Main thread: applies a prepared plan (theme + HUD catalog). */
    fun apply(context: Context, plan: EjmodPlan) {
        EjmodRuntime(manager(context), sink, logger).apply(plan)
    }

    /** Convenience for screens already on the right thread. */
    fun refresh(context: Context): EjmodPlan {
        val plan = prepare(context)
        apply(context, plan)
        return plan
    }
}

/** Applies mod effects with the launcher's existing appearance APIs. */
private class AmberEjmodSink : EjmodEffectSink {

    private val hudPresets = LinkedHashMap<String, List<HudElementPreset>>()

    override fun applyTheme(modId: String, theme: EjmodThemePreset) {
        val accent = colorOf(theme.accentHex)
        val end = theme.accentEndHex?.let { colorOf(it) }
        AmberUi.setAccent(if (end != null) customGradientId(accent, end) else customAccentId(accent))
        if (theme.tintHue != null) {
            AmberUi.setTint(true, theme.tintHue, theme.tintTone ?: 55)
        }
        theme.themeMode?.let { AmberUi.setThemeMode(it) }
    }

    override fun clearTheme() {
        AmberUi.applySettings(SettingsManager.settings.value)
    }

    @Synchronized
    override fun setHudWidgets(modId: String, widgets: List<EjmodHudWidget>) {
        hudPresets[modId] = EjmodHudPresets.presetsFor(modId, widgets)
        publishHud()
    }

    @Synchronized
    override fun clearHudWidgets() {
        hudPresets.clear()
        HudElementCatalog.clearExternalPresets(EJMOD_HUD_OWNER)
    }

    private fun publishHud() {
        HudElementCatalog.setExternalPresets(EJMOD_HUD_OWNER, hudPresets.values.flatten())
    }

    private fun colorOf(hex: String): Color {
        val value = hex.toLongOrNull(16) ?: 0L
        return Color((0xFF000000L or (value and 0xFFFFFFL)).toInt())
    }
}
