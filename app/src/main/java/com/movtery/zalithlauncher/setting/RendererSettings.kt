/*
 * Ellen Joe Launcher — Phase 1 integration shim (see docs/ZALITH_INTEGRATION.md).
 * Members/defaults mirror the original Zalith RendererSettings; in-memory only.
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors (Zalith Launcher 2)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.setting

import com.movtery.zalithlauncher.game.version.installed.GraphicsApi
import com.movtery.zalithlauncher.setting.enums.ResolutionRule

object RendererSettings : SettingsRegistry() {
    val renderer = stringSetting("renderer", "")
    val sfpewPluginLayer = boolSetting("sfpewPluginLayer", false)
    val sfpewRelaxedContext = boolSetting("sfpewRelaxedContext", false)
    val vulkanDriver = stringSetting("vulkanDriver", "default turnip")
    val graphicsApi = enumSetting("graphicsApi", GraphicsApi.DEFAULT_OPENGL)
    val resolutionRatio = intSetting("resolutionRatio", 100, 25..300)
    val resolutionRule = enumSetting("resolutionRule", ResolutionRule.PERCENTAGE)
    val customResolutionWidth = intSetting("customResolutionWidth", 0)
    val customResolutionHeight = intSetting("customResolutionHeight", 0)
    val gameFullScreen = boolSetting("gameFullScreen", true)
    val sustainedPerformance = boolSetting("sustainedPerformance", false)
    val requestMaxRefreshRate = boolSetting("requestMaxRefreshRate", true)
    val zinkPreferSystemDriver = boolSetting("zinkPreferSystemDriver", false)
    val vsyncInZink = boolSetting("vsyncInZink", false)
    val dumpShaders = boolSetting("dumpShaders", false)
}
