/*
 * Ellen Joe Launcher — Phase 1 integration shim (see docs/ZALITH_INTEGRATION.md).
 * Based on the BuildKeys constants that Zalith generates at build time
 * (zalith-engine/ZalithLauncher/build.gradle.kts, "buildKeys { ... }").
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

package com.movtery.zalithlauncher

/**
 * Ellen Phase 1 shim replacing the generated Zalith `BuildKeys` class.
 * Members are plain `val`s (not consts) so Java callers keep using
 * `BuildKeys.INSTANCE.getX()` exactly like after the original codegen.
 */
object BuildKeys {
    val LAUNCHER_NAME: String = "Ellen Joe Launcher"
    val LAUNCHER_IDENTIFIER: String = "ellen_joe_launcher"
    val LAUNCHER_SHORT_NAME: String = "EllenJoe"
    val URL_HOME: String = ""
    val OAUTH_CLIENT_ID: String = ""
    val CURSEFORGE_API: String = ""
    val BUILD_ARCH: String = "arm64"
}
