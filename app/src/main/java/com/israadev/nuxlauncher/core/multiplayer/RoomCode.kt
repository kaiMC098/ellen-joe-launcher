package com.israadev.nuxlauncher.core.multiplayer

import kotlin.random.Random

/**
 * Aturan kode room dan nama pemain, murni tanpa Android maupun jaringan.
 *
 * Kode memakai alfabet tanpa huruf/angka yang mudah tertukar (I, O, 0, 1) supaya bisa dibacakan
 * lewat suara atau diketik ulang. Bentuk kanonik selalu huruf besar tanpa spasi; tanda hubung dan
 * spasi hanya untuk tampilan.
 */
object RoomCode {

    const val LENGTH = 6
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val MAX_NAME = 16

    /** Huruf besar, hanya huruf/angka: "abc-def" -> "ABCDEF". */
    fun normalize(raw: String): String =
        raw.filter { it.isLetterOrDigit() }.uppercase()

    /** True bila [raw] (setelah dinormalkan) adalah kode room yang sah. */
    fun isValid(raw: String): Boolean {
        val code = normalize(raw)
        return code.length == LENGTH && code.all { it in ALPHABET }
    }

    /** Kode kanonik, atau null bila tidak sah. */
    fun canonical(raw: String): String? = normalize(raw).takeIf { isValid(it) }

    fun generate(random: Random = Random.Default): String =
        buildString(LENGTH) {
            repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
        }

    /** Bentuk tampilan: "ABCDEF" -> "ABC-DEF". */
    fun grouped(raw: String): String {
        val code = normalize(raw)
        return if (code.length > 3) code.substring(0, 3) + "-" + code.substring(3) else code
    }

    /** Nama pemain: dipangkas, spasi beruntun menjadi satu. */
    fun normalizeName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ")

    /** Nama 1..[MAX_NAME] karakter setelah dipangkas, tanpa karakter kendali. */
    fun isValidName(raw: String): Boolean {
        val name = normalizeName(raw)
        return name.length in 1..MAX_NAME && name.none { it.isISOControl() }
    }
}
