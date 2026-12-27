package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageListTest {
    @Test
    fun currentComesFirst() {
        assertEquals(listOf("ur", "ur_Latn", "en"), LanguageList.startingAt(listOf("en", "ur", "ur_Latn"), 1))
        assertEquals(listOf("en", "ur"), LanguageList.startingAt(listOf("en", "ur"), 0))
    }

    @Test
    fun slidingUpMovesUp() {
        assertEquals(0, LanguageList.highlighted(0, 100, 3))
        assertEquals(0, LanguageList.highlighted(-300, 100, 3))
        assertEquals(0, LanguageList.highlighted(40, 100, 3))
        assertEquals(1, LanguageList.highlighted(60, 100, 3))
        assertEquals(2, LanguageList.highlighted(900, 100, 3))
    }
}
