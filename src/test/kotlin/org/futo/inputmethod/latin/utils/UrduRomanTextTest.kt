package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test

class UrduRomanTextTest {
    private val fakeModel = mapOf(
        "آپ کیسے ہیں" to "aap kaise hain",
        "میں ٹھیک ہوں" to "main theek hoon",
        "میں meeting میں ہوں" to "main meeting mein hoon",
    )

    private fun convert(text: String, seen: MutableList<String> = mutableListOf()) =
        runBlocking { UrduRomanText.convert(text) { seen.add(it); fakeModel[it] } }

    @Test
    fun convertsEachClauseAndKeepsPunctuation() {
        val seen = mutableListOf<String>()
        assertEquals("aap kaise hain? main theek hoon.", convert("آپ کیسے ہیں؟ میں ٹھیک ہوں۔", seen))
        assertEquals(listOf("آپ کیسے ہیں", "میں ٹھیک ہوں"), seen)
    }

    @Test
    fun latinWordsInsideUrduGoToTheModel() {
        assertEquals("main meeting mein hoon", convert("میں meeting میں ہوں"))
    }

    @Test
    fun latinOnlyTextSkipsTheModel() {
        val seen = mutableListOf<String>()
        assertEquals("OK, thanks!", convert("OK, thanks!", seen))
        assertTrue(seen.isEmpty())
    }

    @Test
    fun fallsBackToTheTableWhenTheModelFails() {
        // Unknown to the fake model, so the word table is used.
        assertEquals(UrduTransliteration.toRoman("کیا حال ہے"), convert("کیا حال ہے"))
        // An implausible answer (Urdu script left in, or far too many words) is rejected too.
        assertEquals(UrduTransliteration.toRoman("کیا"), runBlocking { UrduRomanText.convert("کیا") { "کیا" } })
        assertEquals(UrduTransliteration.toRoman("کیا"), runBlocking { UrduRomanText.convert("کیا") { "a b c d e f" } })
    }

    @Test
    fun longClausesAreSplitForTheModel() {
        val words = List(45) { "ہاں" }
        val seen = mutableListOf<String>()
        runBlocking { UrduRomanText.convert(words.joinToString(" ")) { seen.add(it); it.split(" ").joinToString(" ") { "haan" } } }
        assertEquals(listOf(20, 20, 5), seen.map { it.split(" ").size })
    }

    @Test
    fun aPieceTheModelCannotDoIsTriedInHalves() {
        val words = List(8) { "ہاں" }.joinToString(" ")
        val result = runBlocking {
            UrduRomanText.convert(words) { piece ->
                piece.split(" ").takeIf { it.size <= 4 }?.joinToString(" ") { "haan" }
            }
        }
        assertEquals(List(8) { "haan" }.joinToString(" "), result)
    }

    @Test
    fun plausibility() {
        assertTrue(UrduRomanText.plausible(3, "aap kaise hain"))
        assertTrue(UrduRomanText.plausible(2, "theek hai"))
        assertFalse(UrduRomanText.plausible(4, "haan"))
        assertFalse(UrduRomanText.plausible(20, List(12) { "a" }.joinToString(" ")))
        assertFalse(UrduRomanText.plausible(1, "a b c d e"))
        assertFalse(UrduRomanText.plausible(1, ""))
    }
}
