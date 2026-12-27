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

    // The clock here says Sunday 27 December 2026, 2:04 PM
    private fun text(words: String) = match(words)?.text

    @Test
    fun beforeAndAfter() {
        for (before in listOf("pehly", "pehle", "pehlay", "pahle", "phly", "ago", "before", "back")) {
            assertEquals(before, "12:04 PM", text("2 ghanty $before"))
        }
        for (after in listOf("ma", "mai", "mein", "me", "main", "tak", "k baad", "ke baad", "bd",
            "baad mein", "bad mein", "later", "from now", "baad")) {
            assertEquals(after, "4:04 PM", text("2 ghanty $after"))
        }
        for (unit in listOf("ghnty", "gantay", "ghanton", "ghanta", "hours", "h")) {
            assertEquals(unit, "4:04 PM", text("in 2 $unit"))
        }
        assertEquals("2:09 PM", text("5 mnt baad"))
        assertEquals("4:04 PM", text("after 2 hours"))
        assertEquals("4:04 PM", text("within 2 hours"))
        assertEquals("4:04 PM", text("۲ گھنٹے میں"))
        assertEquals("12:04 PM", text("دو گھنٹے پہلے"))
    }

    @Test
    fun amountsInWords() {
        assertEquals("4:04 PM", text("do ghanty baad"))
        assertEquals("3:04 PM", text("ek ghante baad"))
        assertEquals("3:04 PM", text("aik ghanta bad"))
        assertEquals("2:34 PM", text("aadha ghanta baad"))
        assertEquals("2:34 PM", text("adha ghanta baad"))
        assertEquals("3:34 PM", text("derh ghanty baad"))
        assertEquals("3:34 PM", text("deŕh ghanty baad"))
        assertEquals("2:49 PM", text("paun ghanta baad"))
        assertEquals("3:34 PM", text("1.5 ghanty baad"))
        assertEquals("3:04 PM", text("in an hour"))
        assertEquals("1:34 PM", text("half an hour ago"))
        assertEquals("4:04 PM", text("two hours later"))
    }

    @Test
    fun days() {
        fun date(words: String) = match(words)?.let { it.dayOffset to it.text }
        assertEquals(3 to "Wed, 30 Dec", date("3 din baad"))
        assertEquals(-3 to "Thu, 24 Dec", date("teen din pehly"))
        assertEquals(2 to "Tue, 29 Dec", date("in 2 days"))
        assertEquals(14 to "Sun, 10 Jan", date("2 hafty baad"))
        assertEquals(-7 to "Sun, 20 Dec", date("a week ago"))
        assertEquals(60 to "Sat, 27 Feb", date("2 mahiny baad"))
        assertEquals(-60 to "Tue, 27 Oct", date("do maheeny pehly"))
        assertEquals(-730 to "2024", date("2 saal pehly"))
        assertEquals(365 to "2027", date("1 sal baad"))
        assertEquals("(30 Dec)", match("3 din baad")?.appended)
        assertNull(match("derh din baad"))
    }

    @Test
    fun onTheClock() {
        // Without a part of the day, the next time the clock shows it
        assertEquals("5:00 PM", text("5 bajay"))
        assertEquals("1:00 AM", text("1 bje"))
        for (word in listOf("bajay", "bajy", "baje", "bje")) assertEquals("3:00 PM", text("3 $word"))
        assertEquals("5:00 AM", text("subah 5 bajay"))
        assertEquals("6:00 AM", text("6 baje subha"))
        assertEquals("2:00 PM", text("dopahar 2 bajay"))
        assertEquals("12:00 PM", text("dophar 12 bajay"))
        assertEquals("5:00 PM", text("shaam ko 5 bajay"))
        assertEquals("7:00 PM", text("7 bajay sham"))
        assertEquals("10:00 PM", text("raat 10 bajay"))
        assertEquals("1:00 AM", text("rat k 1 bje"))
        assertEquals("12:00 AM", text("raat 12 bajay"))
        assertEquals("5:15 PM", text("sawa 5 bajay"))
        assertEquals("5:30 PM", text("saarhay paanch bajay"))
        assertEquals("5:45 PM", text("paunay 6 bajay"))
        assertEquals("2:30 PM", text("dhai baje"))
        assertEquals("5:30 PM", text("5:30 bajay tak"))
        assertEquals("(5:00 PM)", match("5 bajay")?.appended)
    }

    @Test
    fun englishWordsNeedTheWholePhrase() {
        for (words in listOf("sham", "a rat", "sal", "din", "do", "what a din", "2 din", "give me",
            "do ghanty", "that was bad", "in the main", "bajay", "a minute", "2 days", "30 baad")) {
            assertNull(words, match(words))
        }
    }

    @Test
    fun otherWords() {
        for (text in listOf("3 hours", "in three", "in 0 min", "30 baad", "next week", "")) {
            assertNull(text, match(text))
        }
        assertNull(match("time", language = "tr"))
    }
}
