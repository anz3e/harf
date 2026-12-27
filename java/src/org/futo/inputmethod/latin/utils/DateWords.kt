package org.futo.inputmethod.latin.utils

import java.util.Calendar
import java.util.Locale

/**
 * Dates for day words. "aaj" gives today's, "kal" means both tomorrow and yesterday so it gives
 * both, "parso" the day after and the day before. A weekday gives the next and the last one;
 * "agle"/"next" or "pichle"/"last" before it picks one of them. A part of the day after one of
 * these ("kal subah", "aaj raat") keeps its dates, and "day after tomorrow" is two days ahead.
 *
 * Kept free of Android so it can be unit tested.
 */
object DateWords {
    /** [dayOffset] is 0 for today, positive for days ahead and negative for days back. */
    data class Match(val dayOffset: Int, val text: String) {
        /** What a tap adds after the words, "(27 Dec)". */
        val appended: String
            get() = "(" + text.substring(text.indexOfFirst { it == ',' || it == '،' } + 2) + ")"
    }

    private val TODAY = setOf("today", "aaj", "aj", "آج")
    private val TOMORROW = setOf("tomorrow", "tmrw", "tmr")
    private val YESTERDAY = setOf("yesterday", "yday")
    private val TOMORROW_OR_YESTERDAY = setOf("kal", "kl", "کل")
    private val TWO_DAYS = setOf("parso", "parsu", "parson", "parsoon", "parsun", "پرسوں")

    // Only count after a day word: some are English words of their own.
    private val PARTS_OF_DAY = setOf(
        "subah", "subha", "suba", "subh", "dopahar", "dopaher", "dopehar", "dopeher", "dophar",
        "dupehar", "shaam", "sham", "raat", "rat", "صبح", "دوپہر", "شام", "رات")

    private val WEEKDAY_NAMES: Map<String, Int> = buildMap {
        fun day(day: Int, vararg names: String) = names.forEach { put(it, day) }
        day(Calendar.MONDAY, "monday", "peer", "pir", "پیر")
        day(Calendar.TUESDAY, "tuesday", "mangal", "منگل")
        day(Calendar.WEDNESDAY, "wednesday", "budh", "بدھ")
        day(Calendar.THURSDAY, "thursday", "jumeraat", "jumerat", "jumeraaat", "jummerat", "جمعرات")
        day(Calendar.FRIDAY, "friday", "jumma", "juma", "jummah", "jumah", "jummy", "jumay", "جمعہ", "جمعے")
        day(Calendar.SATURDAY, "saturday")
        day(Calendar.SUNDAY, "sunday", "itwar", "itwaar", "itvar", "aitwar", "اتوار")
    }

    // On its own "hafta" usually means a week, so it only counts as Saturday after next or last.
    private val SATURDAY_AFTER_NEXT_OR_LAST =
        setOf("hafta", "haftay", "hafty", "hafte", "haftey", "ہفتہ", "ہفتے")

    private val NEXT = setOf("next", "agla", "agle", "agli", "agly", "aglay", "agley", "اگلا", "اگلے", "اگلی")
    private val LAST = setOf(
        "last", "pichla", "pichle", "pichli", "pichly", "pichlay", "پچھلا", "پچھلے", "پچھلی")

    // "kal" is a different word in some languages.
    private val LANGUAGES = setOf("en", "ur")

    private val WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    private val MONTHS = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val URDU_WEEKDAYS = listOf(
        "اتوار", "پیر", "منگل", "بدھ", "جمعرات", "جمعہ", "ہفتہ")
    private val URDU_MONTHS = listOf(
        "جنوری", "فروری", "مارچ", "اپریل", "مئی", "جون",
        "جولائی", "اگست", "ستمبر", "اکتوبر", "نومبر", "دسمبر")

    // Arabic keyboards type the same letters with their own code points.
    private fun plain(word: String) = RomanAccents.remove(word).replace("\u0627\u0653", "\u0622")
        .replace('\u0643', '\u06A9').lowercase(Locale.ROOT)

    /**
     * Dates for [word] typed on a [language] keyboard, by the clock in [now]. [previous] is the
     * word before it, if any, and [earlier] the one before that. The next day comes before the
     * last one.
     */
    fun matches(
        word: String,
        language: String,
        now: Calendar = Calendar.getInstance(),
        previous: String? = null,
        earlier: String? = null,
    ): List<Match> {
        if (language !in LANGUAGES) return emptyList()
        val key = plain(word)
        val before = previous?.let(::plain)
        if (key in PARTS_OF_DAY) {
            if (previous == null || before!! in PARTS_OF_DAY) return emptyList()
            return matches(previous, language, now, earlier)
        }
        if (earlier != null && plain(earlier) == "day") {
            val urdu = false
            if (before == "after" && key in TOMORROW) return listOf(Match(2, format(now, 2, urdu)))
            if (before == "before" && key in YESTERDAY) return listOf(Match(-2, format(now, -2, urdu)))
        }
        val next = before in NEXT
        val last = before in LAST
        fun either(ahead: Int, back: Int) = when {
            next -> listOf(ahead)
            last -> listOf(back)
            else -> listOf(ahead, back)
        }

        val weekday = WEEKDAY_NAMES[key]
            ?: if ((next || last) && key in SATURDAY_AFTER_NEXT_OR_LAST) Calendar.SATURDAY else null
        val offsets = when {
            weekday != null -> {
                // Today's own weekday means a week ahead and a week back.
                val ahead = (weekday - now.get(Calendar.DAY_OF_WEEK) + 7) % 7
                either(if (ahead == 0) 7 else ahead, if (ahead == 0) -7 else ahead - 7)
            }
            key in TODAY -> listOf(0)
            key in TOMORROW -> listOf(1)
            key in YESTERDAY -> listOf(-1)
            key in TOMORROW_OR_YESTERDAY -> listOf(1, -1)
            key in TWO_DAYS -> either(2, -2)
            else -> return emptyList()
        }
        val urdu = key.any { it in '\u0600'..'\u06FF' }
        return offsets.map { Match(it, format(now, it, urdu)) }
    }

    /** "Sun, 27 Dec": the weekday, the day and the month, never the year. */
    fun format(now: Calendar, dayOffset: Int, urdu: Boolean): String {
        val day = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, dayOffset) }
        val weekday = day.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val month = day.get(Calendar.MONTH)
        val number = day.get(Calendar.DAY_OF_MONTH)
        return if (urdu) "${URDU_WEEKDAYS[weekday]}، $number ${URDU_MONTHS[month]}"
        else "${WEEKDAYS[weekday]}, $number ${MONTHS[month]}"
    }
}
