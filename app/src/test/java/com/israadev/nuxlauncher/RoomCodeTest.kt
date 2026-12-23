package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.multiplayer.RoomCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RoomCodeTest {

    @Test
    fun `normalize strips separators and uppercases`() {
        assertEquals("ABCDEF", RoomCode.normalize(" abc-def "))
        assertEquals("ABCDEF", RoomCode.normalize("A B C D E F"))
        assertEquals("", RoomCode.normalize(" - "))
    }

    @Test
    fun `generated codes are always valid and avoid ambiguous characters`() {
        val random = Random(42)
        repeat(200) {
            val code = RoomCode.generate(random)
            assertEquals(RoomCode.LENGTH, code.length)
            assertTrue(RoomCode.isValid(code))
            assertTrue(code.none { it in "IO01" })
            assertTrue(code.all { it in RoomCode.ALPHABET })
        }
        // Seed sama = kode sama, jadi bisa diulang di tes.
        assertEquals(RoomCode.generate(Random(7)), RoomCode.generate(Random(7)))
    }

    @Test
    fun `validation rejects wrong length or unknown characters`() {
        assertTrue(RoomCode.isValid("ABCDEF"))
        assertTrue(RoomCode.isValid("abc-def"))
        assertFalse(RoomCode.isValid(""))
        assertFalse(RoomCode.isValid("ABCDE"))
        assertFalse(RoomCode.isValid("ABCDEFG"))
        assertFalse(RoomCode.isValid("ABCDEI")) // I tidak ada di alfabet
        assertFalse(RoomCode.isValid("ABCDE0")) // 0 tidak ada di alfabet
        assertNull(RoomCode.canonical("ABCDE0"))
        assertEquals("ABCDEF", RoomCode.canonical("abc-def"))
    }

    @Test
    fun `grouped is for display only`() {
        assertEquals("ABC-DEF", RoomCode.grouped("abcdef"))
        assertEquals("ABC", RoomCode.grouped("abc"))
        assertEquals("", RoomCode.grouped(""))
    }

    @Test
    fun `player names are trimmed, bounded and control free`() {
        assertEquals("Ellen Joe", RoomCode.normalizeName("  Ellen   Joe  "))
        assertTrue(RoomCode.isValidName("Ellen"))
        assertTrue(RoomCode.isValidName("a"))
        assertTrue(RoomCode.isValidName("x".repeat(RoomCode.MAX_NAME)))
        assertFalse(RoomCode.isValidName(""))
        assertFalse(RoomCode.isValidName("   "))
        assertFalse(RoomCode.isValidName("x".repeat(RoomCode.MAX_NAME + 1)))
        assertFalse(RoomCode.isValidName("a\u0000b"))
    }
}
