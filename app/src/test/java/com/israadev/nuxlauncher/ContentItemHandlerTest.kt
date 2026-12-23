package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.extension.ContentImportResult
import com.israadev.nuxlauncher.core.extension.ContentItem
import com.israadev.nuxlauncher.core.extension.ContentItemHandler
import com.israadev.nuxlauncher.core.extension.ContentItemHandlerRegistry
import com.israadev.nuxlauncher.core.extension.ContentKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentItemHandlerTest {

    private fun item(
        kind: ContentKind = ContentKind.MOD,
        name: String = "example.jar",
        source: String = "/storage/emulated/0/Download/example.jar",
        size: Long = 42L,
        sha1: String? = "a".repeat(40)
    ) = ContentItem(kind = kind, displayName = name, source = source, sizeBytes = size, sha1 = sha1)

    private class FakeHandler(
        override val id: String,
        private val kinds: Set<ContentKind>
    ) : ContentItemHandler {
        var imports = 0
        override fun canHandle(item: ContentItem): Boolean = item.kind in kinds
        override fun import(item: ContentItem, instanceId: String): ContentImportResult {
            imports++
            return ContentImportResult.Imported("/instances/$instanceId/${item.displayName}")
        }
    }

    @Test
    fun `json round trip keeps every field`() {
        val original = item()
        assertEquals(original, ContentItem.fromJson(original.toJson()))
    }

    @Test
    fun `kind ids are case insensitive and unknown ids fall back`() {
        assertEquals(ContentKind.MOD, ContentKind.fromId("MOD"))
        assertEquals(ContentKind.RESOURCE_PACK, ContentKind.fromId(" resourcepack "))
        assertEquals(ContentKind.UNKNOWN, ContentKind.fromId("nope"))
        assertEquals(ContentKind.UNKNOWN, ContentKind.fromId(null))
    }

    @Test
    fun `validation rejects blank fields, negative size and bad sha1`() {
        val problems = item(name = "", source = "", size = -2L, sha1 = "xyz").validate()
        assertEquals(4, problems.size)
        assertTrue(item().validate().isEmpty())
    }

    @Test
    fun `fromJson rejects malformed or invalid payloads`() {
        assertNull(ContentItem.fromJson("not json"))
        assertNull(ContentItem.fromJson("""{"kind":"mod","displayName":"","source":"/a.jar"}"""))
        // Wrong JSON type for displayName is treated as missing, then fails validation.
        assertNull(ContentItem.fromJson("""{"kind":"mod","displayName":5,"source":"/a.jar"}"""))
        // Unknown kind is accepted as UNKNOWN instead of failing.
        assertEquals(
            ContentKind.UNKNOWN,
            ContentItem.fromJson("""{"kind":"weird","displayName":"a","source":"/a.jar"}""")?.kind
        )
    }

    @Test
    fun `registry picks the first matching handler and skips when none matches`() {
        val modHandler = FakeHandler("mods", setOf(ContentKind.MOD))
        val worldHandler = FakeHandler("worlds", setOf(ContentKind.WORLD))
        val registry = ContentItemHandlerRegistry(listOf(modHandler, worldHandler))

        assertSame(modHandler, registry.find(item(kind = ContentKind.MOD)))
        assertSame(worldHandler, registry.find(item(kind = ContentKind.WORLD)))
        assertNull(registry.find(item(kind = ContentKind.SHADER_PACK)))

        val result = registry.import(item(kind = ContentKind.SHADER_PACK), "inst_1")
        assertTrue(result is ContentImportResult.Skipped)
        assertTrue((result as ContentImportResult.Skipped).reason.contains("shaderpack"))
        assertEquals(0, modHandler.imports)
    }

    @Test
    fun `registering an existing id replaces the handler in place`() {
        val registry = ContentItemHandlerRegistry(listOf(FakeHandler("mods", setOf(ContentKind.MOD))))
        val replacement = FakeHandler("mods", setOf(ContentKind.WORLD))
        registry.register(replacement)

        assertEquals(1, registry.all().size)
        assertSame(replacement, registry.find(item(kind = ContentKind.WORLD)))
        assertNull(registry.find(item(kind = ContentKind.MOD)))
        assertTrue(registry.unregister("mods"))
        assertTrue(registry.all().isEmpty())
    }
}
