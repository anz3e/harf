package org.futo.inputmethod.latin.utils

import org.futo.inputmethod.latin.utils.LanguageToggle.Lists
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageToggleTest {
    private val start = Lists(setOf("en_US:a:", "en_US:b:", "ur_PK:c:"), emptySet())

    @Test
    fun turningOffMovesEveryLayoutOfTheLanguage() {
        val off = LanguageToggle.set(start, "en_US", false)
        assertEquals(Lists(setOf("ur_PK:c:"), setOf("en_US:a:", "en_US:b:")), off)
        assertEquals(start, LanguageToggle.set(off, "en_US", true))
    }

    @Test
    fun theLastLanguageStaysOn() {
        val one = LanguageToggle.set(start, "ur_PK", false)
        assertEquals(one, LanguageToggle.set(one, "en_US", false))
    }

    @Test
    fun anUnknownLanguageChangesNothing() {
        assertEquals(start, LanguageToggle.set(start, "fr", false))
        assertEquals(start, LanguageToggle.set(start, "en_US", true))
    }
}
