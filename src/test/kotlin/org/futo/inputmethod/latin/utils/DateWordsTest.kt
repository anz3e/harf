package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class DateWordsTest {
    private fun on(year: Int, month: Int, day: Int) = GregorianCalendar(year, month - 1, day, 23, 59)

    private fun texts(word: String, language: String = "en", now: Calendar = on(2026, 12, 26)) =
        DateWords.matches(word, language, now).map { it.text }

    @Test
    fun today() {
        for (word in listOf("aaj", "Aaj", "today", "TODAY")) {
            assertEquals(word, listOf("Saturday, 26 December"), texts(word))
        }
        assertEquals(listOf("ہفتہ، 26 دسمبر"), texts("آج", "ur"))
    }

    @Test
    fun kalIsBothDays() {
        assertEquals(listOf("Sunday, 27 December", "Friday, 25 December"), texts("kal", "ur"))
        assertEquals(listOf("اتوار، 27 دسمبر", "جمعہ، 25 دسمبر"), texts("کل", "ur"))
        assertEquals(listOf(1, -1), DateWords.matches("kal", "ur", on(2026, 12, 26)).map { it.dayOffset })
    }

    @Test
    fun crossesMonthsAndYears() {
        assertEquals(listOf("Friday, 1 January"), texts("tomorrow", now = on(2026, 12, 31)))
        assertEquals(listOf("Tuesday, 29 February"), texts("yesterday", now = on(2028, 3, 1)))
    }

    @Test
    fun otherWordsAndLanguages() {
        for (word in listOf("", "aj", "aaja", "kala", "todays", "day")) assertTrue(word, texts(word).isEmpty())
        assertTrue(texts("kal", "tr").isEmpty())
    }
}
