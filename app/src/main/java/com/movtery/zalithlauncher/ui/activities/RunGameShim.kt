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
import com.ellenjoe.launcher.ui.GameActivity
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.launch.LaunchConfig
import com.movtery.zalithlauncher.game.version.installed.Version
import java.io.File

/**
 * Ellen Phase 1 shim, wired in Phase 2: in the original app these started
 * VMActivity; here they start Ellen's GameActivity (process `:game`) with
 * the same extras contract (BUNDLE_RUN_GAME / INTENT_GAME_CONFIG).
 * GameLaunchFlow calls [runGame] after its download/verify phases.
 */
fun runGame(
    context: Context,
    version: Version,
    account: Account,
) {
    context.startActivity(
        GameActivity.createIntent(context, LaunchConfig(version, account))
    )
}

fun runJar(
    context: Context,
    jarFile: File,
    jreName: String? = null,
    customArgs: String? = null
) {
    // JVM-jar mode is not part of the Ellen MVP; GameActivity currently
    // only implements the Minecraft GAME handler. Deliberate no-op.
}
