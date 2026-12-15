/*
 * Ellen Joe Launcher — Phase 1 integration shim (see docs/ZALITH_INTEGRATION.md).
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

package com.movtery.zalithlauncher.ui.activities

import android.content.Context
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.version.installed.Version
import java.io.File

/**
 * Ellen Phase 1 shim: in the original app these started VMActivity.
 * Ellen's GameActivity does not exist yet (Phase 2), so launching is a
 * deliberate no-op for now — GameLaunchFlow/JvmLauncher compile and their
 * download/preparation steps still run.
 */
fun runGame(
    context: Context,
    version: Version,
    account: Account,
) {
    // Phase 2: start Ellen GameActivity with LaunchConfig(version, account).
}

fun runJar(
    context: Context,
    jarFile: File,
    jreName: String? = null,
    customArgs: String? = null
) {
    // Phase 2: start Ellen GameActivity in JVM mode.
}
