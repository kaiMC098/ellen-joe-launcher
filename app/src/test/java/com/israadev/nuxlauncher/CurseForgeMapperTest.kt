package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.mods.CurseForgeMapper
import org.junit.Assert.assertEquals
import org.junit.Test

/** Folder tujuan berkas modpack CurseForge menurut classId proyeknya. */
class CurseForgeMapperTest {

    @Test
    fun `datapacks go to the datapacks folder`() {
        assertEquals("datapacks", CurseForgeMapper.folderFor(6945, "pack.zip"))
    }

    @Test
    fun `known classes map to their folders`() {
        assertEquals("mods", CurseForgeMapper.folderFor(6, "a.jar"))
        assertEquals("resourcepacks", CurseForgeMapper.folderFor(12, "a.zip"))
        assertEquals("shaderpacks", CurseForgeMapper.folderFor(6552, "a.zip"))
    }

    @Test
    fun `unknown classes fall back by extension`() {
        assertEquals("mods", CurseForgeMapper.folderFor(null, "a.jar"))
        assertEquals("resourcepacks", CurseForgeMapper.folderFor(null, "a.zip"))
    }
}
