package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterMorphTest {
    private val delta = 0.001f

    /** Every letter 10 wide, centered, as the strip lays a word out. */
    private fun pieces(word: String): List<MorphPiece<String>> {
        if (!LetterMorph.canSplit(word)) {
            return listOf(MorphPiece(word, -word.length * 5f, word.length * 10f))
        }
        return word.mapIndexed { i, c -> MorphPiece(c.toString(), i * 10f - word.length * 5f, 10f) }
    }

    private fun showing(word: String) =
        LetterMorphState<String>().apply { snapTo(word, pieces(word)) }

    private fun LetterMorphState<String>.morphTo(word: String) = morphTo(word, pieces(word))

    private fun LetterMorphState<String>.drawn() = (leaving + current).map { it.content to it.x }

    @Test
    fun keepsSharedStartAndEnd() {
        assertArrayEquals(intArrayOf(0, 1, 2, -1, -1), LetterMorph.match("sug", "sugge"))
        assertArrayEquals(intArrayOf(-1, -1, -1, -1, 5, 6), LetterMorph.match("weather", "summer"))
        assertArrayEquals(intArrayOf(0, 1, 2, 3), LetterMorph.match("same", "same"))
    }

    @Test
    fun matchesInTheMiddleWithoutCrossing() {
        assertArrayEquals(intArrayOf(4, -1), LetterMorph.match("typos", "su"))
        assertArrayEquals(intArrayOf(0, -1, -1, -1, 2, -1, -1), LetterMorph.match("the", "trident"))
        assertEquals(1, LetterMorph.match("ab", "ba").count { it >= 0 })
        val match = LetterMorph.match("tomorrow", "motorway").filter { it >= 0 }
        assertEquals(match.sorted().distinct(), match)
    }

    @Test
    fun usesEachRepeatedLetterOnce() {
        val match = LetterMorph.match("leter", "letter").filter { it >= 0 }
        assertEquals(listOf(0, 1, 2, 3, 4), match)
    }

    @Test
    fun handlesEmptyAndUnrelatedWords() {
        assertEquals(0, LetterMorph.match("abc", "").size)
        assertArrayEquals(intArrayOf(-1, -1), LetterMorph.match("", "ab"))
        assertArrayEquals(intArrayOf(-1, -1), LetterMorph.match("xyz", "ab"))
    }

    @Test
    fun splitsOnlyWhatLooksTheSameInPieces() {
        for (word in listOf("kidhr", "\"su\"", "don't", "2+2=4", "½", "café", "привет", "26 December")) {
            assertTrue(word, LetterMorph.canSplit(word))
        }
        val whole = listOf(
            "کدھر", "سلام", "हिन्दी", "👍", "❤️", "👨‍👩‍👧", "1️⃣", "cafe\u0301", "ok👍", "שלום",
            "a".repeat(LetterMorph.MAX_SPLIT_LENGTH + 1)
        )
        for (word in whole) assertFalse(word, LetterMorph.canSplit(word))
    }

    @Test
    fun startsWhereTheOldWordWasAndEndsWhereTheNewOneBelongs() {
        val state = showing("typos")
        state.morphTo("su")
        state.step(0f, 1f)
        val s = state.current[0]
        assertEquals(15f, s.x, delta)
        assertEquals(1f, s.alpha, delta)
        // The new letter starts invisible next to the letter it follows.
        assertEquals(25f, state.current[1].x, delta)
        assertEquals(0f, state.current[1].alpha, delta)
        assertEquals("typo", state.leaving.joinToString("") { it.content })

        state.step(0.5f, 1f)
        assertTrue(s.x > -10f && s.x < 15f)
        // The leaving letters stay attached to the one that moves.
        assertEquals(s.x - 10f, state.leaving.last().x, delta)

        state.step(1f, 1f)
        assertEquals(listOf("s" to -10f, "u" to 0f), state.drawn())
        assertTrue(state.current.all { it.alpha == 1f && it.scale == 1f })
    }

    @Test
    fun everythingIsInPlaceJustBeforeTheEnd() {
        for ((old, new) in listOf("t" to "triedn", "cursor" to "sun", "abc" to "xyz", "سلام" to "salam")) {
            val state = showing(old)
            state.morphTo(new)
            state.step(0.9999f, 1f)
            for (piece in state.current) {
                assertEquals("$old > $new", piece.homeX, piece.x, 0.1f)
                assertEquals("$old > $new", 1f, piece.alpha, 0.01f)
            }
            assertTrue("$old > $new", state.leaving.all { it.alpha < 0.01f })
        }
    }

    @Test
    fun aChangeMidwayContinuesFromWhatIsOnScreen() {
        val state = showing("the")
        state.morphTo("trident")
        state.step(0.4f, 1f)
        val before = (state.leaving + state.current).filter { it.alpha >= 0.02f }
            .map { Triple(it.content, it.x, it.alpha) }
            .sortedWith(compareBy({ it.second }, { it.first }))

        state.morphTo("trying")
        state.step(0f, 1f)
        val after = (state.leaving + state.current).filter { it.alpha >= 0.02f }
            .map { Triple(it.content, it.x, it.alpha) }
            .sortedWith(compareBy({ it.second }, { it.first }))
        assertEquals(before, after)
    }

    @Test
    fun aSecondChangeBeforeAnyFrameStillStartsInPlace() {
        val state = showing("typos")
        state.morphTo("su")
        state.morphTo("sug")
        state.step(0f, 1f)
        assertEquals(15f, state.current[0].x, delta)
    }

    @Test
    fun fastTypingKeepsTheWordVisible() {
        // A new letter every 80 ms, which is faster than one animation.
        val state = showing("s")
        for (word in listOf("su", "sug", "sugg", "sugge", "sugges", "suggest")) {
            state.morphTo(word)
            for (frame in 0..5) state.step(frame * 16f / LetterMorph.DURATION_MS, 1f)
            assertTrue(word, state.current.dropLast(2).all { it.alpha > 0.5f })
            assertTrue(word, state.leaving.size < 10)
        }
    }

    @Test
    fun joinedScriptsFadeAsOnePieceWithoutMoving() {
        val state = showing("کیا")
        state.morphTo("کیسے")
        state.step(0.3f, 1f)
        assertEquals(listOf("کیا" to -15f, "کیسے" to -20f), state.drawn())
        assertTrue(state.current.single().alpha in 0.1f..0.9f)
        assertEquals(1f, state.current.single().scale, delta)
        assertEquals(1f, state.leaving.single().scale, delta)
    }

    @Test
    fun longWordsAreSqueezedToTheirSlot() {
        val state = showing("abcd")
        state.step(1f, 0.5f)
        assertEquals(-10f, state.current[0].x, delta)
        state.morphTo("ab")
        state.step(0f, 1f)
        assertEquals(-10f, state.current[0].x, delta)
        assertEquals(0.5f, state.current[0].fit, delta)
        state.step(1f, 1f)
        assertEquals(-10f, state.current[0].x, delta)
        assertEquals(1f, state.current[0].fit, delta)
    }

    @Test
    fun restylingDoesNotDisturbTheAnimation() {
        val state = showing("typos")
        state.morphTo("su")
        state.step(0.5f, 1f)
        val before = state.drawn()
        state.restyle(pieces("su"))
        assertEquals(before, state.drawn())
        state.step(0.5f, 1f)
        assertEquals(before, state.drawn())
    }
}
