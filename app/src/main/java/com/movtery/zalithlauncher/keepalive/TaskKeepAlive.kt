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

package com.movtery.zalithlauncher.keepalive

import android.content.Context
import java.util.concurrent.atomic.AtomicInteger

/**
 * Ellen Phase 1 shim: the original kept downloads alive with a foreground
 * service (TaskKeepAliveService, not copied). This only tracks the active
 * task count; Phase 2 can wire a real service if needed.
 */
object TaskKeepAlive {
    private val activeCount = AtomicInteger(0)

    val count: Int get() = activeCount.get()

    @JvmStatic
    fun initialize(context: Context) {
        // no-op in Phase 1 shim
    }

    @JvmStatic
    @Synchronized
    fun acquire() {
        activeCount.incrementAndGet()
    }

    @JvmStatic
    @Synchronized
    fun release() {
        activeCount.updateAndGet { if (it > 0) it - 1 else 0 }
    }

    @JvmStatic
    @Synchronized
    fun reset() {
        activeCount.set(0)
    }
}
