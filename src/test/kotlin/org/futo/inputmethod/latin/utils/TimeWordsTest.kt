package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.GregorianCalendar

class TimeWordsTest {
    private val now = GregorianCalendar(2026, 11, 27, 14, 4)

    private fun match(text: String, is24: Boolean = false, language: String = "en") =
        TimeWords.match(text, language, is24, now)

    @Test
    fun timeNow() {
        assertEquals(TimeWords.Match(true, "2:04 PM", "2:04 PM"), match("time"))
        assertEquals("14:04", match("the Time ", is24 = true)?.text)
        assertNull(match("sometime"))
        assertNull(match("time  "))
    }

    @Test
    fun inAWhile() {
        assertEquals(TimeWords.Match(false, "5:04 PM", "(5:04 PM)"), match("call me in 3 hours"))
        assertEquals("2:34 PM", match("in 30 minutes ")?.text)
        assertEquals("2:34 PM", match("30 min baad")?.text)
        assertEquals("5:04 PM", match("3 ghantay baad")?.text)
        assertEquals("3:04 PM", match("1 ghanta baad")?.text)
        assertEquals("2:49 PM", match("45mint bad")?.text)
        assertEquals("2:34 PM", match("30 منٹ بعد", language = "ur")?.text)
        assertEquals("12:04 AM, 28 Dec", match("in 10 hours")?.text)
    }

    @Test
    fun otherWords() {
        for (text in listOf("3 hours", "in three hours", "in 0 min", "30 baad", "in 3 days", "")) {
            assertNull(text, match(text))
        }
        assertNull(match("time", language = "tr"))
    }
}
