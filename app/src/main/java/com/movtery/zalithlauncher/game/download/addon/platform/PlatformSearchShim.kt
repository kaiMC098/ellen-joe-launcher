/*
 * Ellen Joe Launcher — Phase 1 integration shim (see docs/ZALITH_INTEGRATION.md).
 * Minimal Modrinth-only replacement for Zalith's AbstractPlatformSearcher /
 * mirroredPlatformSearcher / mirroredModrinthSource, covering exactly what
 * modlike/ModVersions.kt calls. Fetches versions from the public Modrinth API
 * via the copied httpGetJson helper. No MCIM mirror searcher in Phase 1.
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

package com.movtery.zalithlauncher.game.download.addon.platform

import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models.ModrinthVersion
import com.movtery.zalithlauncher.utils.network.httpGetJson

class ModrinthSearcher(val source: String = "modrinth") {
    suspend fun getVersions(projectID: String): List<ModrinthVersion> {
        return httpGetJson("https://api.modrinth.com/v2/project/$projectID/version")
    }
}

fun mirroredModrinthSource(
    @Suppress("unused") enabledMirror: Boolean = true
): List<ModrinthSearcher> = listOf(ModrinthSearcher())

suspend fun <E, T> mirroredPlatformSearcher(
    searchers: List<E>,
    block: suspend (E) -> T
): T {
    require(searchers.isNotEmpty()) { "Searcher list must not be empty." }
    var lastException: Exception? = null
    for (searcher in searchers) {
        try {
            return block(searcher)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            lastException = e
        }
    }
    throw lastException ?: IllegalStateException("All searchers failed")
}
