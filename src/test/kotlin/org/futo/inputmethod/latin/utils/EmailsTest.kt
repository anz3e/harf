package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmailsTest {
    @Test
    fun picksTheAddressOutOfTheText() {
        assertEquals("sam.lee@example.com", Emails.typedAt("write to sam.lee@example.com ", true))
        assertEquals("a_b+c@mail.co.uk", Emails.typedAt("(a_b+c@mail.co.uk).\n", true))
        assertEquals("sam@example.org", Emails.typedAt("sam@example.org", true))
        for (text in listOf("sam@", "@sam", "sam@example", "a @ b.com", "sam@example.com  ", "")) {
            assertNull(text, Emails.typedAt(text, true))
        }
        // Cut off at the front, so it may be only the end of a longer one.
        assertNull(Emails.typedAt("sam@example.com", false))
        assertEquals("sam@example.com", Emails.typedAt("x sam@example.com", false))
    }

    @Test
    fun dropsTheCapitalFromTheStartOfASentence() {
        assertEquals("sam@example.com", Emails.typedAt("Sam@example.com ", true))
        assertEquals("SamLee@example.com", Emails.typedAt("SamLee@example.com ", true))
    }

    @Test
    fun offersByTheStart() {
        val known = listOf("sam@work.example", "sam.lee@example.com", "lee@example.com")
        assertEquals(listOf("sam@work.example", "sam.lee@example.com"), Emails.startingWith(known, "sam"))
        assertEquals(listOf("sam.lee@example.com"), Emails.startingWith(known, "Sam."))
        assertEquals(emptyList<String>(), Emails.startingWith(known, "sa"))
        assertEquals(emptyList<String>(), Emails.startingWith(known, "lee@example.com"))
    }
}
