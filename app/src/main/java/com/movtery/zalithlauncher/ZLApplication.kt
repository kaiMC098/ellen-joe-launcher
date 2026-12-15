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

package com.movtery.zalithlauncher

import com.movtery.zalithlauncher.utils.device.Architecture

/**
 * Ellen Phase 1 shim: the copied engine code only reads
 * `ZLApplication.DEVICE_ARCHITECTURE` from the original Application class
 * (which also did Hilt/Coil/MMKV setup that Ellen does not have).
 * Phase 2 should initialise this from Ellen's own Application.onCreate.
 */
class ZLApplication {
    companion object {
        @JvmStatic
        var DEVICE_ARCHITECTURE: Int = Architecture.getDeviceArchitecture()
    }
}
