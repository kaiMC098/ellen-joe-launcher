package com.israadev.nuxlauncher.core.ejmod

/**
 * Version comparison for `minLauncherVersion`.
 *
 * Mods are written by hand, so this is deliberately forgiving: `1.0`, `1.0.0` and `v1.0.0+dev` all
 * read as the same release. Only the leading numeric segments count; a pre-release suffix
 * (`1.2.0-rc1`) is treated like its release for the minimum check, and build metadata after `+`
 * is ignored.
 */
object EjmodVersions {

    /** Numeric segments of [version], ignoring a leading "v", a suffix after "-" and metadata after "+". */
    fun segments(version: String): List<Int> {
        val trimmed = version.trim()
        if (trimmed.isEmpty()) return emptyList()
        val core = trimmed
            .removePrefix("v").removePrefix("V")
            .substringBefore('+')
            .substringBefore('-')
        return core.split('.').mapNotNull { part ->
            val digits = part.takeWhile { it.isDigit() }
            digits.toIntOrNull()
        }
    }

    /** < 0 when [a] is older than [b], 0 when equal, > 0 when newer. Missing segments count as 0. */
    fun compare(a: String, b: String): Int {
        val pa = segments(a)
        val pb = segments(b)
        val max = maxOf(pa.size, pb.size)
        for (i in 0 until max) {
            val diff = pa.getOrElse(i) { 0 }.compareTo(pb.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    /** True when [version] is the same as or newer than [min]. Unknown text compares as 0. */
    fun isAtLeast(version: String, min: String): Boolean = compare(version, min) >= 0
}
