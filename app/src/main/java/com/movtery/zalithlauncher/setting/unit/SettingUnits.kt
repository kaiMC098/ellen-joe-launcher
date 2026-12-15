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

package com.movtery.zalithlauncher.setting.unit

import android.os.Parcelable
import androidx.compose.ui.geometry.Offset
import kotlinx.parcelize.Parcelize

class BooleanSettingUnit(key: String, defaultValue: Boolean) :
    AbstractSettingUnit<Boolean>(key, defaultValue) {
    override fun saveValue(v: Boolean): Boolean = v
}

class IntSettingUnit(
    key: String,
    defaultValue: Int,
    val valueRange: IntRange
) : AbstractSettingUnit<Int>(key, defaultValue) {
    override fun saveValue(v: Int): Int = v.coerceIn(valueRange)

    override fun updateState(value: Int) {
        super.updateState(value.coerceIn(valueRange))
    }
}

class NullableIntSettingUnit(
    key: String,
    defaultValue: Int?,
    val valueRange: IntRange
) : AbstractSettingUnit<Int?>(key, defaultValue) {
    override fun saveValue(v: Int?): Int? = v?.coerceIn(valueRange)

    override fun updateState(value: Int?) {
        super.updateState(value?.coerceIn(valueRange))
    }
}

class LongSettingUnit(
    key: String,
    defaultValue: Long,
    val valueRange: LongRange
) : AbstractSettingUnit<Long>(key, defaultValue) {
    override fun saveValue(v: Long): Long = v.coerceIn(valueRange)

    override fun updateState(value: Long) {
        super.updateState(value.coerceIn(valueRange))
    }
}

class FloatSettingUnit(
    key: String,
    defaultValue: Float,
    val valueRange: ClosedFloatingPointRange<Float>
) : AbstractSettingUnit<Float>(key, defaultValue) {
    override fun saveValue(v: Float): Float = v.coerceIn(valueRange)

    override fun updateState(value: Float) {
        super.updateState(value.coerceIn(valueRange))
    }
}

class StringSettingUnit(key: String, defaultValue: String) :
    AbstractSettingUnit<String>(key, defaultValue) {
    override fun saveValue(v: String): String = v
}

class StringListSettingUnit(
    key: String,
    defaultValue: List<String>
) : AbstractSettingUnit<List<String>>(key, defaultValue) {
    override fun saveValue(v: List<String>): List<String> = v
}

class EnumSettingUnit<E : Enum<E>>(
    key: String,
    defaultValue: E,
    @Suppress("unused") private val getEnum: (String) -> E?
) : AbstractSettingUnit<E>(key, defaultValue) {
    override fun saveValue(v: E): E = v
}

inline fun <reified E : Enum<E>> enumSettingUnit(
    key: String,
    defaultValue: E
): EnumSettingUnit<E> {
    return EnumSettingUnit(
        key = key,
        defaultValue = defaultValue,
        getEnum = { raw -> enumValues<E>().firstOrNull { it.name == raw } }
    )
}

class OffsetSettingUnit(
    key: String,
    defaultValue: Offset
) : AbstractSettingUnit<Offset>(key, defaultValue) {
    override fun saveValue(v: Offset): Offset = v
}

class ParcelableSettingUnit<E : Parcelable>(
    key: String,
    defaultValue: E,
    @Suppress("unused") private val clazz: Class<E>
) : AbstractSettingUnit<E>(key, defaultValue) {
    override fun saveValue(v: E): E = v
}

inline fun <reified E : Parcelable> parcelableSettingUnit(
    key: String,
    defaultValue: E
): ParcelableSettingUnit<E> {
    return ParcelableSettingUnit(
        key = key,
        defaultValue = defaultValue,
        clazz = E::class.java
    )
}

// Kept for source compatibility with the original StringListSettingUnit file.
@Parcelize
private data class ListParcelable(val value: List<String>) : Parcelable
