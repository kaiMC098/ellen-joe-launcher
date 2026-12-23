package com.israadev.nuxlauncher.core.ejmod

/**
 * A launcher-mod error: a stable [code] for logs/tests and a [message] that can be shown to the user.
 *
 * Codes are plain strings (not an enum) so a future parser release can add one without breaking
 * saved state or existing readers.
 */
data class EjmodError(val code: String, val message: String) {
    override fun toString(): String = "$code: $message"

    companion object {
        const val NOT_FOUND = "not_found"
        const val CORRUPT_ZIP = "corrupt_zip"
        const val TOO_LARGE = "too_large"
        const val TOO_MANY_ENTRIES = "too_many_entries"
        const val UNSAFE_ENTRY = "unsafe_entry"
        const val UNEXPECTED_ENTRY = "unexpected_entry"
        const val MISSING_MANIFEST = "missing_manifest"
        const val INVALID_MANIFEST = "invalid_manifest"
        const val UNSUPPORTED_API = "unsupported_api"
        const val INCOMPATIBLE_VERSION = "incompatible_version"
        const val UNKNOWN_PERMISSION = "unknown_permission"
        const val PERMISSION_MISSING = "permission_missing"
        const val MISSING_RESOURCE = "missing_resource"
        const val INVALID_THEME = "invalid_theme"
        const val INVALID_HUD = "invalid_hud"
        const val DUPLICATE_ID = "duplicate_id"
        const val INSTALL_FAILED = "install_failed"
    }
}

/** Ok with a value, or Invalid with one [EjmodError]. Never throws for expected problems. */
sealed interface EjmodResult<out T> {
    data class Ok<T>(val value: T) : EjmodResult<T>
    data class Invalid(val error: EjmodError) : EjmodResult<Nothing>
}

@Suppress("UNCHECKED_CAST")
fun <T> EjmodResult<T>.valueOrNull(): T? = (this as? EjmodResult.Ok<*>)?.value as? T

fun <T> EjmodResult<T>.errorOrNull(): EjmodError? = (this as? EjmodResult.Invalid)?.error

internal fun invalid(code: String, message: String): EjmodResult.Invalid =
    EjmodResult.Invalid(EjmodError(code, message))
