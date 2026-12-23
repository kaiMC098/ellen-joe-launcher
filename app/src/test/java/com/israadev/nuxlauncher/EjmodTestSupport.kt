package com.israadev.nuxlauncher

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Shared fixtures for the .ejmod tests. */
internal object EjmodTestSupport {

    const val MOD_ID = "com.example.ellen-theme"

    fun manifest(
        id: String = MOD_ID,
        name: String = "Ellen Theme",
        version: String = "1.0.0",
        minLauncherVersion: String = "1.0.0",
        author: String = "Example Author",
        permissions: List<String> = listOf("theme", "hud.widgets"),
        apiVersion: Int = 1,
        description: String = "Contoh mod tema dan HUD."
    ): String {
        val permissionsJson = permissions.joinToString(",") { "\"$it\"" }
        return """
            {
              "apiVersion": $apiVersion,
              "id": "$id",
              "name": "$name",
              "version": "$version",
              "minLauncherVersion": "$minLauncherVersion",
              "author": "$author",
              "description": "$description",
              "permissions": [$permissionsJson]
            }
        """.trimIndent()
    }

    fun theme(accent: String = "6B4BD1", end: String? = "C04B9C"): String = buildString {
        append("{\"accent\":\"").append(accent).append('"')
        if (end != null) append(",\"accentEnd\":\"").append(end).append('"')
        append(",\"tintHue\":280,\"tintTone\":60,\"themeMode\":\"dark\"}")
    }

    fun hud(): String = """
        {
          "widgets": [
            {"id": "fps_badge", "label": "FPS Badge", "kind": "fps", "xPercent": 4, "yPercent": 4},
            {"id": "hello_text", "label": "Hello", "kind": "text", "properties": {"text": "Halo!"}},
            {"id": "home_cmd", "label": "Ke Home", "kind": "action:command",
             "properties": {"command": "/home", "action": "toggle"}}
          ]
        }
    """.trimIndent()

    fun writeZip(file: File, entries: List<Pair<String, ByteArray>>): File {
        ZipOutputStream(file.outputStream()).use { out ->
            for ((name, bytes) in entries) {
                out.putNextEntry(ZipEntry(name))
                out.write(bytes)
                out.closeEntry()
            }
        }
        return file
    }

    fun writeZip(file: File, entries: Map<String, String>): File =
        writeZip(file, entries.map { (name, text) -> name to text.toByteArray() })

    /** A valid .ejmod with the given overrides; null removes an entry. */
    fun validEjmod(
        file: File,
        manifest: String? = manifest(),
        theme: String? = theme(),
        hud: String? = hud(),
        extra: Map<String, String> = mapOf("widgets/notice.txt" to "contoh aset")
    ): File {
        val entries = LinkedHashMap<String, ByteArray>()
        manifest?.let { entries["manifest.json"] = it.toByteArray() }
        theme?.let { entries["theme.json"] = it.toByteArray() }
        hud?.let { entries["hud.json"] = it.toByteArray() }
        for ((name, text) in extra) entries[name] = text.toByteArray()
        return writeZip(file, entries.toList())
    }
}
