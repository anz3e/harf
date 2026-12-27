package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class DateWordsTest {
    private fun on(year: Int, month: Int, day: Int) = GregorianCalendar(year, month - 1, day, 23, 59)

    // Saturday 26 December 2026
    private fun texts(
        word: String, language: String = "en", now: Calendar = on(2026, 12, 26), previous: String? = null,
    ) = DateWords.matches(word, language, now, previous).map { it.text }

    private fun offsets(word: String, previous: String? = null) =
        DateWords.matches(word, "ur", on(2026, 12, 26), previous).map { it.dayOffset }

    @Test
    fun today() {
        for (word in listOf("aaj", "Aaj", "aj", "today", "TODAY")) {
            assertEquals(word, listOf("Sat, 26 Dec"), texts(word))
        }
        assertEquals(listOf("ہفتہ، 26 دسمبر"), texts("آج", "ur"))
    }

    @Test
    fun oneAndTwoDaysEitherWay() {
        assertEquals(listOf("Sun, 27 Dec", "Fri, 25 Dec"), texts("kal", "ur"))
        assertEquals(listOf(1, -1), offsets("kl"))
        assertEquals(listOf("اتوار، 27 دسمبر", "جمعہ، 25 دسمبر"), texts("کل", "ur"))
        assertEquals(listOf(1), offsets("tmrw"))
        assertEquals(listOf(-1), offsets("yday"))
        for (word in listOf("parso", "parsu", "parson")) assertEquals(listOf(2, -2), offsets(word))
        assertEquals(listOf(2), offsets("parso", "agle"))
        assertEquals(listOf(-2), offsets("parso", "pichle"))
    }

    @Test
    fun weekdaysBothWays() {
        assertEquals(listOf("Mon, 28 Dec", "Mon, 21 Dec"), texts("monday"))
        assertEquals(listOf(2, -5), offsets("peer"))
        assertEquals(listOf(3, -4), offsets("mangal"))
        assertEquals(listOf(6, -1), offsets("jumma"))
        assertEquals(listOf(1, -6), offsets("itwar"))
        // Today's own weekday.
        assertEquals(listOf(7, -7), offsets("saturday"))
    }

    @Test
    fun nextOrLastPicksOne() {
        for (before in listOf("next", "agla", "agle", "agli", "agly", "aglay", "Next")) {
            assertEquals(before, listOf(6), offsets("juma", before))
        }
        for (before in listOf("last", "pichla", "pichle", "pichli", "pichly", "pichlay")) {
            assertEquals(before, listOf(-1), offsets("juma", before))
        }
        assertTrue(offsets("hafta").isEmpty())
        assertEquals(listOf(7), offsets("hafta", "agla"))
        assertEquals(listOf(-7), offsets("hafta", "pichlay"))
        assertTrue(offsets("week", "next").isEmpty())
    }

    @Test
    fun moreSpellingsAndPhrases() {
        assertEquals(listOf(1), offsets("tmr"))
        for (word in listOf("parsoon", "parsun")) assertEquals(listOf(2, -2), offsets(word))
        assertEquals(listOf(1, -6), offsets("itwaar"))
        assertEquals(listOf(5, -2), offsets("jummerat"))
        for (word in listOf("jummy", "jumay")) assertEquals(listOf(6, -1), offsets(word))
        assertEquals(listOf(7), offsets("hafty", "agly"))
        fun phrase(word: String, previous: String?, earlier: String?) = DateWords.matches(
            word, "en", on(2026, 12, 26), previous, earlier).map { it.dayOffset }
        assertEquals(listOf(2), phrase("tomorrow", "after", "day"))
        assertEquals(listOf(-2), phrase("yesterday", "before", "day"))
        assertEquals(listOf(1), phrase("tomorrow", "after", null))
        assertEquals(listOf(1, -1), phrase("subah", "kal", null))
        assertEquals(listOf(0), phrase("raat", "aaj", null))
        assertEquals(listOf(6), phrase("sham", "juma", "agle"))
        assertTrue(phrase("sham", null, null).isEmpty())
        assertTrue(phrase("rat", "a", null).isEmpty())
    }

    @Test
    fun tapAddsDayAndMonth() {
        assertEquals("(27 Dec)", DateWords.matches("tmrw", "en", on(2026, 12, 26))[0].appended)
        assertEquals("(27 دسمبر)", DateWords.matches("کل", "ur", on(2026, 12, 26))[0].appended)
    }

    @Test
    fun crossesMonthsAndYears() {
        assertEquals(listOf("Fri, 1 Jan"), texts("tomorrow", now = on(2026, 12, 31)))
        assertEquals(listOf("Tue, 29 Feb"), texts("yesterday", now = on(2028, 3, 1)))
    }

    @Test
    fun otherWordsAndLanguages() {
        for (word in listOf("", "aaja", "kala", "todays", "day", "next", "week")) {
            assertTrue(word, texts(word).isEmpty())
        }
        assertTrue(texts("kal", "tr").isEmpty())
    }

    @Test
    fun lastWords() {
        assertEquals(LastWords.Words("jumma", "agle", "you"), LastWords.of("see you agle jumma "))
        assertEquals(LastWords.Words("کل", null), LastWords.of("کل"))
        assertEquals(LastWords.Words("kal", null), LastWords.of("ok, kal"))
        assertNull(LastWords.of("kal  "))
        assertNull(LastWords.of("kal."))
        assertNull(LastWords.of("kal\n"))
        assertNull(LastWords.of(""))
    }
}
