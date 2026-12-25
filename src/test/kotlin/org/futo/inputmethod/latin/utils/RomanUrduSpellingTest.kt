package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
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
    fun leavesRightWordsAlone() {
        assertEquals("mera meri kam kaam", mine.apply("mera meri kam kaam"))
        assertEquals("meeting see xyzzy", mine.apply("meeting see xyzzy"))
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
