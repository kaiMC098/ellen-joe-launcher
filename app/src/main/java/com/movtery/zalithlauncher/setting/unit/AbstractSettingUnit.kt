/*
 * Ellen Joe Launcher — Phase 1 integration shim (see docs/ZALITH_INTEGRATION.md).
 * In-memory re-implementation of Zalith's setting/unit API surface
 * (originally backed by MMKV via setting/launcherMMKV()).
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

package com.movtery.zalithlauncher.setting.unit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Ellen Phase 1 shim: keeps the exact `.flow` / `.state` / `.getValue()` /
 * `.save()` / `.save(v)` / `.updateState(v)` / `.reset()` surface of the
 * original (MMKV-backed) unit, but stores the value only in memory.
 * Persistence wiring (SharedPreferences) is a Phase 2 task.
 */
abstract class AbstractSettingUnit<V>(
    val key: String,
    val defaultValue: V
) {
    private val _flow = MutableStateFlow(defaultValue)

    val isMaterialized: Boolean get() = true

    val flow: StateFlow<V> get() = _flow

    val state: V
        @Composable get() = _flow.collectAsState().value

    protected abstract fun saveValue(v: V): V

    fun init() {
        // No persistent store to re-read in the Phase 1 shim.
    }

    fun getValue(): V = _flow.value

    fun save() {
        _flow.value = saveValue(_flow.value)
    }

    fun save(value: V) {
        _flow.value = saveValue(value)
    }

    open fun updateState(value: V) {
        _flow.value = value
    }

    fun reset() {
        save(defaultValue)
    }
}
