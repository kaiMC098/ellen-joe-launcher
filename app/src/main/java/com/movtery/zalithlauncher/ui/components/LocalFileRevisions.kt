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

package com.movtery.zalithlauncher.ui.components

import java.io.File

/**
 * Ellen Phase 1 shim: Zalith's Compose image components used this to notice
 * local file changes. Ellen has no such components yet, so it is a no-op
 * revision counter. Only used by context/Contexts.kt (copyLocalFile).
 */
object LocalFileRevisions {
    @Volatile
    private var generation: Long = 0L

    val revalidationGeneration: Long get() = generation

    fun revisionOf(file: File): Long = generation

    fun notifyChanged(vararg files: File?) {
        generation++
    }
}
