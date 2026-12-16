package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.ContentSource
import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.CurseForgeClient
import com.ellenjoe.launcher.data.contentSourceFor
import com.ellenjoe.launcher.data.curseForgeModIdFromSlug
import com.ellenjoe.launcher.data.decodeAppSettings
import com.ellenjoe.launcher.data.encodeAppSettings
import com.ellenjoe.launcher.data.shouldCallCurseForge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkClientsTest {

    @Test
    fun cfSearchParsesModsWithAndWithoutLogo() {
        val json = """
            {"data":[
              {"id":238222,"gameId":432,"name":"Just Enough Items","slug":"just-enough-items",
               "summary":"Xem công thức và cách chế tạo","downloadCount":123456789,"classId":6,
               "logo":{"id":1,"modId":238222,"title":"JEI","thumbnailUrl":"https://cdn.example/thumb.png","url":"https://cdn.example/logo.png"}},
              {"id":999001,"gameId":432,"name":"No Logo Mod","slug":"no-logo-mod",
               "summary":"Không có logo","downloadCount":42,"classId":4471,"logo":null},
              {"id":555,"gameId":432,"name":"Fancy Shader","slug":"fancy-shader",
               "summary":"Bóng đổ đẹp","downloadCount":777,"classId":6552}
            ],"pagination":{"index":0,"pageSize":18,"resultCount":3,"totalCount":3}}
        """.trimIndent()

        val items = CurseForgeClient.parseSearchJson(json, ContentTab.MOD)

        assertEquals(3, items.size)
        assertEquals("cf:238222", items[0].slug)
        assertEquals("Just Enough Items", items[0].title)
        assertEquals("Xem công thức và cách chế tạo", items[0].description)
        assertEquals(123_456_789L, items[0].downloads)
        assertEquals("https://cdn.example/logo.png", items[0].iconUrl)
        assertEquals("mod", items[0].apiType)
        assertEquals("CurseForge", items[0].source)
        assertEquals(238222, curseForgeModIdFromSlug(items[0].slug))

        assertEquals("cf:999001", items[1].slug)
        assertNull(items[1].iconUrl)
        assertEquals(42L, items[1].downloads)
        assertEquals("modpack", items[1].apiType)

        assertEquals("shader", items[2].apiType)
        assertNull(items[2].iconUrl)
    }

    @Test
    fun cfFilesSelectNewestMatchingGameVersionAndLoader() {
        val json = """
            {"data":[
              {"id":1,"modId":238222,"displayName":"JEI old Fabric","fileName":"jei-old.jar",
               "fileDate":"2026-01-01T00:00:00Z","fileLength":1000,"fileSizeOnDisk":1000,
               "downloadUrl":"https://cdn.example/jei-old.jar","gameVersions":["1.21.4","Fabric"],
               "hashes":[{"value":"aaaa","algo":2},{"value":"1111","algo":1}]},
              {"id":2,"modId":238222,"displayName":"JEI new Forge","fileName":"jei-forge.jar",
               "fileDate":"2026-06-01T00:00:00Z","fileLength":2000,"fileSizeOnDisk":2000,
               "downloadUrl":"https://cdn.example/jei-forge.jar","gameVersions":["1.21.4","Forge"],
               "hashes":[{"value":"2222","algo":1}]},
              {"id":3,"modId":238222,"displayName":"JEI newest Fabric other MC","fileName":"jei-1211.jar",
               "fileDate":"2026-12-01T00:00:00Z","fileLength":3000,"fileSizeOnDisk":3000,
               "downloadUrl":"https://cdn.example/jei-1211.jar","gameVersions":["1.21.1","Fabric"],
               "hashes":[{"value":"3333","algo":1}]},
              {"id":4,"modId":238222,"displayName":"JEI Fabric 1.21.4","fileName":"jei-fabric-1214.jar",
               "fileDate":"2026-03-01T00:00:00Z","fileLength":4096,"fileSizeOnDisk":4096,
               "downloadUrl":"https://cdn.example/jei-fabric.jar","gameVersions":["1.21.4","Fabric","Java 21"],
               "sortableGameVersions":[{"gameVersion":"1.21.4","gameVersionName":"1.21.4"}],
               "hashes":[{"value":"4396","algo":2},{"value":"sha1fabric","algo":1}]}
            ]}
        """.trimIndent()

        val chosen = CurseForgeClient.parseFilesJson(json, "1.21.4", 4, "Just Enough Items")
        assertEquals("https://cdn.example/jei-fabric.jar", chosen.url)
        assertEquals("jei-fabric-1214.jar", chosen.fileName)
        assertEquals(4096L, chosen.size)
        assertEquals("sha1fabric", chosen.sha1)

        // Không lọc loader/phiên bản -> file mới nhất theo fileDate.
        val newest = CurseForgeClient.parseFilesJson(json, "", null, "Just Enough Items")
        assertEquals("jei-1211.jar", newest.fileName)

        // Không lọc phiên bản, lọc Forge -> bản Forge duy nhất.
        val forge = CurseForgeClient.parseFilesJson(json, "", 1, "Just Enough Items")
        assertEquals("jei-forge.jar", forge.fileName)
    }

    @Test
    fun cfFilesMissingDownloadUrlAndNoMatchThrowVietnamese() {
        val locked = """
            {"data":[
              {"id":9,"modId":77,"displayName":"Locked","fileName":"locked.jar",
               "fileDate":"2026-01-01T00:00:00Z","fileLength":10,
               "downloadUrl":null,"gameVersions":["1.21.4","Fabric"],"hashes":[]}
            ]}
        """.trimIndent()
        val lockedError = assertThrows(IllegalStateException::class.java) {
            CurseForgeClient.parseFilesJson(locked, "1.21.4", 4, "Mod khoá tải")
        }
        assertTrue(lockedError.message.orEmpty().contains("downloadUrl"))
        assertTrue(lockedError.message.orEmpty().contains("khoá tải ngoài"))

        val noMatch = assertThrows(IllegalStateException::class.java) {
            CurseForgeClient.parseFilesJson(locked, "1.20.1", 4, "Mod khoá tải")
        }
        assertTrue(noMatch.message.orEmpty().contains("Không tìm thấy"))
    }

    @Test
    fun cfClassIdLoaderAndUrlMapping() {
        assertEquals(6, CurseForgeClient.classIdFor(ContentTab.MOD))
        assertEquals(4471, CurseForgeClient.classIdFor(ContentTab.MODPACK))
        assertEquals(17, CurseForgeClient.classIdFor(ContentTab.WORLD))
        assertEquals(12, CurseForgeClient.classIdFor(ContentTab.RESPACK))
        assertEquals(6552, CurseForgeClient.classIdFor(ContentTab.SHADER))

        assertEquals(1, CurseForgeClient.modLoaderTypeFor("forge"))
        assertEquals(4, CurseForgeClient.modLoaderTypeFor(" Fabric "))
        assertEquals(5, CurseForgeClient.modLoaderTypeFor("QUILT"))
        assertEquals(6, CurseForgeClient.modLoaderTypeFor("neoforge"))
        assertNull(CurseForgeClient.modLoaderTypeFor(""))
        assertNull(CurseForgeClient.modLoaderTypeFor(null))
        assertNull(CurseForgeClient.modLoaderTypeFor("unknown-loader"))
        assertEquals("Fabric", CurseForgeClient.modLoaderNameFor(4))
        assertEquals("NeoForge", CurseForgeClient.modLoaderNameFor(6))
        assertNull(CurseForgeClient.modLoaderNameFor(0))

        val searchUrl = CurseForgeClient.buildSearchUrl(
            ContentTab.MOD, "just enough", "1.21.4", "downloads"
        )
        assertTrue(searchUrl.contains("gameId=432"))
        assertTrue(searchUrl.contains("classId=6"))
        assertTrue(searchUrl.contains("pageSize=18"))
        assertTrue(searchUrl.contains("index=0"))
        assertTrue(searchUrl.contains("sortField=6"))
        assertTrue(searchUrl.contains("sortOrder=desc"))
        assertTrue(searchUrl.contains("gameVersion=1.21.4"))
        assertTrue(searchUrl.contains("searchFilter=just+enough"))
        assertFalse(searchUrl.contains("x-api-key"))

        val filesUrl = CurseForgeClient.buildFilesUrl(238222, "1.21.4", 4)
        assertTrue(filesUrl.contains("/mods/238222/files"))
        assertTrue(filesUrl.contains("modLoaderType=4"))
        assertTrue(filesUrl.contains("gameVersion=1.21.4"))

        val filesUrlNoLoader = CurseForgeClient.buildFilesUrl(238222, "", null)
        assertFalse(filesUrlNoLoader.contains("modLoaderType"))
        assertFalse(filesUrlNoLoader.contains("gameVersion="))
    }

    @Test
    fun cfMissingKeyDecisionSkipsNetworkAndDefaultsStayModrinth() {
        assertEquals(
            ContentSource.CURSEFORGE_MISSING_KEY,
            contentSourceFor("curseforge", "")
        )
        assertEquals(
            ContentSource.CURSEFORGE_MISSING_KEY,
            contentSourceFor(" CurseForge ", "   ")
        )
        assertFalse(shouldCallCurseForge("curseforge", ""))
        assertTrue(shouldCallCurseForge("curseforge", "some-key"))
        assertEquals(ContentSource.CURSEFORGE, contentSourceFor("curseforge", "some-key"))

        assertEquals(ContentSource.MODRINTH, contentSourceFor(null, "some-key"))
        assertEquals(ContentSource.MODRINTH, contentSourceFor("", ""))
        assertEquals(ContentSource.MODRINTH, contentSourceFor("modrinth", "some-key"))
        assertEquals(ContentSource.MODRINTH, contentSourceFor("la-la", ""))

        assertEquals(238222, curseForgeModIdFromSlug("cf:238222"))
        assertNull(curseForgeModIdFromSlug("sodium"))
        assertNull(curseForgeModIdFromSlug("cf:abc"))
    }

    @Test
    fun cfApiKeySettingsRoundTripAndLegacyJsonDefaultsEmpty() {
        val settings = com.ellenjoe.launcher.data.AppSettings(curseForgeApiKey = "  key-123  ")
        val encoded = encodeAppSettings(settings)
        assertTrue(encoded.contains("\"curseForgeApiKey\":\"key-123\""))
        assertEquals("key-123", decodeAppSettings(encoded).curseForgeApiKey)

        // JSON cũ trước Phase 13 thiếu trường: rơi về rỗng, không vỡ decode.
        val legacy = """{"selectedVersion":"1.21.4","ramGB":2.0}"""
        assertEquals("", decodeAppSettings(legacy).curseForgeApiKey)
        assertEquals("1.21.4", decodeAppSettings(legacy).selectedVersion)
    }
}
