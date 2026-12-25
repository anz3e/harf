package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactRankingTest {
    @Test
    fun namesBeingTypedComeBeforeOrdinaryWords() {
        assertEquals(listOf(1002, 1001, 5),
            ContactRanking.scores("kam", listOf(20, 10, 5), "kamal", 1000, topReplaces = false))
        // One that is ahead already keeps its score.
        assertEquals(listOf(5000),
            ContactRanking.scores("kam", listOf(5000), "kamal", 1000, topReplaces = false))
    }

    @Test
    fun namesStayBehindTheTypedWordAndCorrections() {
        assertEquals(listOf(999, 998),
            ContactRanking.scores("will", listOf(20, 10), "will", 1000, topReplaces = false))
        assertEquals(listOf(999),
            ContactRanking.scores("wil", listOf(5000), "will", 1000, topReplaces = true))
    }

    @Test
    fun handlesTheEdges() {
        assertEquals(listOf(3), ContactRanking.scores("kam", listOf(3), null, 0, false))
        assertEquals(emptyList<Int>(), ContactRanking.scores("kam", emptyList(), "x", 1, false))
        assertEquals(listOf(Int.MAX_VALUE, Int.MAX_VALUE - 1),
            ContactRanking.scores("kam", listOf(2, 1), "kamal", Int.MAX_VALUE, false))
        assertEquals(listOf(Int.MIN_VALUE),
            ContactRanking.scores("kam", listOf(2), "kam", Int.MIN_VALUE, false))
    }

    @Test
    fun onlyLongerNamesWithTheTypedStartCount() {
        assertTrue(ContactRanking.isCompletion("kam", "Kamran"))
        assertFalse(ContactRanking.isCompletion("kamran", "Kamran"))
        assertFalse(ContactRanking.isCompletion("k", "Kamran"))
        assertFalse(ContactRanking.isCompletion("ham", "Kamran"))
    }
}
