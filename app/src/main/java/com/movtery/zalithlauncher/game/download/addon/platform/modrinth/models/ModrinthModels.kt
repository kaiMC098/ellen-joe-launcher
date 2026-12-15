/*
 * Ellen Joe Launcher — Phase 1 integration shim (see docs/ZALITH_INTEGRATION.md).
 * Minimal Modrinth version/file models with the fields the copied code uses
 * (ModVersions/ModVersion and GameInstaller's Fabric-API download):
 * name, versionNumber, gameVersions, files, and file url/hashes/fileName.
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

package com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models

import com.movtery.zalithlauncher.game.download.addon.platform.PlatformVersion
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
class ModrinthVersion(
    @SerialName("name")
    val name: String = "",
    @SerialName("version_number")
    val versionNumber: String = "",
    @SerialName("game_versions")
    val gameVersions: Array<String> = emptyArray(),
    @SerialName("date_published")
    val datePublished: String = "",
    @SerialName("files")
    val files: Array<ModrinthFile> = emptyArray()
) : PlatformVersion {
    override suspend fun initFile(currentProjectId: String): Boolean {
        return files.getPrimary() != null
    }

    override fun platformDatePublished(): Instant =
        runCatching { Instant.parse(datePublished) }.getOrDefault(Instant.EPOCH)
}

@Serializable
class ModrinthFile(
    @SerialName("hashes")
    val hashes: Hash = Hash(),
    @SerialName("url")
    val url: String = "",
    @SerialName("filename")
    val fileName: String = "",
    @SerialName("primary")
    val primary: Boolean = false,
    @SerialName("size")
    val size: Long = 0L,
    @SerialName("file_type")
    val fileType: String? = null
) {
    @Serializable
    class Hash(
        @SerialName("sha1")
        val sha1: String = "",
        @SerialName("sha512")
        val sha512: String = ""
    )
}

fun Array<ModrinthFile>.getPrimary(): ModrinthFile? {
    if (isEmpty()) return null
    return find { it.primary } ?: this[0]
}
