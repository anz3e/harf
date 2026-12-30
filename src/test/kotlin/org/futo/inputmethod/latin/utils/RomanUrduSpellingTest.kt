package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words here are made up for the test; they are not anyone's dictionary. */
class RomanUrduSpellingTest {
    private fun spelling(vararg words: Pair<String, Int>, english: Set<String> = emptySet()) =
        RomanUrduSpelling(
            words.associate { it.first.lowercase() to RomanUrduSpelling.Entry(it.first, it.second) }
        ) { it in english }

    private val mine = spelling(
        "yaar" to 200, "kidhr" to 150, "gaib" to 90, "ha" to 220, "hai" to 110,
        "theek" to 160, "mera" to 180, "meri" to 180, "kam" to 140, "kaam" to 160,
        english = setOf("meeting", "see"),
    )

    @Test
    fun respellsVoiceOutputTheUsersWay() {
        assertEquals("yaar kidhr gaib ha", mine.apply("yaar kidhar gayab hai"))
        assertEquals("yaar kidhr", mine.apply("yar kidr"))
        assertEquals("theek ha", mine.apply("thik hai"))
    }

    @Test
    fun usesSpellingsWrittenWithAccents() {
        // What the dictionary loader keeps: accented words too, not Urdu script or digits.
        listOf("hai\u0144", "\u1e6dheek", "la\u0155ki", "kyun", "can't")
            .forEach { assertTrue(it, RomanAccents.isRomanWord(it)) }
        listOf("\u06c1\u06d2", "b2b", "kya ha").forEach { assertFalse(it, RomanAccents.isRomanWord(it)) }

        val accented = spelling("hai\u0144" to 200, "\u1e6dheek" to 160, "la\u0155ki" to 120)
        assertEquals("hai\u0144 \u1e6dheek la\u0155ki", accented.apply("hain theek larki"))
    }

    @Test
    fun leavesRightWordsAlone() {
        assertEquals("mera meri kam kaam", mine.apply("mera meri kam kaam"))
        assertEquals("meeting see xyzzy", mine.apply("meeting see xyzzy"))
    }

    @Test
    fun neverTurnsAShortVowelWordIntoALongOne() {
        assertEquals("kam", spelling("kam" to 60, "kaam" to 220).apply("kam"))
        assertEquals("deen", spelling("din" to 200).apply("deen"))
        assertEquals("kaam", spelling("kam" to 200).apply("kaam"))
        assertEquals("theek yar", spelling("theek" to 90, "yar" to 90).apply("thik yaar"))
    }

    @Test
    fun accentedLettersStayInTheirWords() {
        assertEquals("gaŕi baŕi", spelling("gaŕi" to 200, "baŕi" to 150).apply("gari baŕi"))
        assertEquals("kaam", spelling("kam" to 200).apply("kaam"))
    }

    @Test
    fun keepsCapitalsAndPunctuation() {
        assertEquals("Yaar, kidhr?", mine.apply("Yar, kidhar?"))
    }

    @Test
    fun doesNothingWithoutADictionary() {
        assertEquals("yar kidr", spelling().apply("yar kidr"))
    }
}
