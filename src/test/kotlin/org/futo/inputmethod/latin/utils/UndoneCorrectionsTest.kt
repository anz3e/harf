package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoneCorrectionsTest {
    private fun undo(times: Int, stored: String = "") =
        (1..times).fold(stored) { s, _ -> UndoneCorrections.undone(s, "kidr", "kids") }

    @Test
    fun onlyOfferedAfterThreeUndos() {
        assertFalse(UndoneCorrections.isOfferOnly(undo(1), "kidr", "kids"))
        assertFalse(UndoneCorrections.isOfferOnly(undo(2), "kidr", "kids"))
        assertTrue(UndoneCorrections.isOfferOnly(undo(3), "kidr", "kids"))
        assertTrue(UndoneCorrections.isOfferOnly(undo(5), "Kidr", "Kids"))
        assertFalse(UndoneCorrections.isOfferOnly(undo(3), "kidr", "kid"))
    }

    @Test
    fun pickingItMakesItAutomaticAgain() {
        val stored = UndoneCorrections.forget(undo(3), "kidr", "Kids")
        assertFalse(UndoneCorrections.isOfferOnly(stored, "kidr", "kids"))
        assertEquals("", stored)
    }

    @Test
    fun keepsPairsApartAndIgnoresNonsense() {
        val two = UndoneCorrections.undone(undo(3), "teh", "the")
        assertEquals(listOf("teh", "kidr"), UndoneCorrections.parse(two).map { it.typed })
        assertEquals(two, UndoneCorrections.undone(two, "a", "A"))
        assertEquals(two, UndoneCorrections.undone(two, "a\tb", "c"))
        assertEquals(emptyList<UndoneCorrections.Pair>(), UndoneCorrections.parse("junk\nmore\tjunk"))
    }
}
