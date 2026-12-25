package org.futo.inputmethod.latin.utils

import java.util.Calendar
import java.util.Locale

/**
 * Dates for day words: "aaj" or "today" gives today's, "kal" means both tomorrow and yesterday so
 * it gives both.
 *
 * Kept free of Android so it can be unit tested.
 */
object DateWords {
    /** [dayOffset] is 0 for today, 1 for tomorrow and -1 for yesterday. */
    data class Match(val dayOffset: Int, val text: String)

    private val TODAY = intArrayOf(0)
    private val TOMORROW = intArrayOf(1)
    private val YESTERDAY = intArrayOf(-1)
    private val TOMORROW_OR_YESTERDAY = intArrayOf(1, -1)

    private val LATIN = mapOf(
        "today" to TODAY, "aaj" to TODAY,
        "tomorrow" to TOMORROW,
        "yesterday" to YESTERDAY,
        "kal" to TOMORROW_OR_YESTERDAY,
    )
    private val URDU = mapOf("آج" to TODAY, "کل" to TOMORROW_OR_YESTERDAY)

    // "kal" is a different word in some languages.
    private val LANGUAGES = setOf("en", "ur")

    private val WEEKDAYS = listOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
    private val MONTHS = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December")
    private val URDU_WEEKDAYS = listOf(
        "اتوار", "پیر", "منگل", "بدھ", "جمعرات", "جمعہ", "ہفتہ")
    private val URDU_MONTHS = listOf(
        "جنوری", "فروری", "مارچ", "اپریل", "مئی", "جون",
        "جولائی", "اگست", "ستمبر", "اکتوبر", "نومبر", "دسمبر")

    /** Dates for [word] typed on a [language] keyboard, by the clock in [now]. */
    fun matches(word: String, language: String, now: Calendar = Calendar.getInstance()): List<Match> {
        if (language !in LANGUAGES) return emptyList()
        // Arabic keyboards type the same letters with their own code points.
        val plain = word.replace("\u0627\u0653", "\u0622").replace('\u0643', '\u06A9')
        val urdu = URDU[plain]
        val offsets = urdu ?: LATIN[word.lowercase(Locale.ROOT)] ?: return emptyList()
        return offsets.map { Match(it, format(now, it, urdu != null)) }
    }

    private fun format(now: Calendar, dayOffset: Int, urdu: Boolean): String {
        val day = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, dayOffset) }
        val weekday = day.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val month = day.get(Calendar.MONTH)
        val number = day.get(Calendar.DAY_OF_MONTH)
        return if (urdu) "${URDU_WEEKDAYS[weekday]}، $number ${URDU_MONTHS[month]}"
        else "${WEEKDAYS[weekday]}, $number ${MONTHS[month]}"
    }
}
