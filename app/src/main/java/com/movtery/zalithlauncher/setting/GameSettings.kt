/*
 * Ellen Joe Launcher — Phase 1 integration shim (see docs/ZALITH_INTEGRATION.md).
 * Members/defaults mirror the original Zalith GameSettings (MMKV-backed);
 * this shim is in-memory only.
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

import com.movtery.zalithlauncher.BuildKeys

object GameSettings : SettingsRegistry() {
    val versionIsolation = boolSetting("versionIsolation", true)
    val skipGameIntegrityCheck = boolSetting("skipGameIntegrityCheck", false)
    val versionCustomInfo = stringSetting("versionCustomInfo", "${BuildKeys.LAUNCHER_IDENTIFIER}[zl_version]")
    val javaRuntime = stringSetting("javaRuntime", "")
    val autoPickJavaRuntime = boolSetting("autoPickJavaRuntime", true)
    val ramAllocation = intSetting("ramAllocation", null, min = 256)
    val jvmArgs = stringSetting("jvmArgs", "")
    val disableNativeLibPlugins = stringListSetting("nativeLibPlugins", emptyList())
    val showLogAutomatic = boolSetting("showLogAutomatic", false)
    val logTextSize = intSetting("logTextSize", 15, 5..20)
    val logBufferFlushInterval = intSetting("logBufferFlushInterval", 200, 100..1000)
}
