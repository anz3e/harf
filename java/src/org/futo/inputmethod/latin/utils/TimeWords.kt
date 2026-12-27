package org.futo.inputmethod.latin.utils

import java.util.Calendar
import java.util.Locale

/**
 * Times for time words: "time" gives the time now, "in 3 hours" or "30 min baad" the time it
 * will be then.
 *
 * Kept free of Android so it can be unit tested.
 */
object TimeWords {
    /** [text] is what the strip shows and [appended] what a tap adds after the words. */
    data class Match(val isNow: Boolean, val text: String, val appended: String)

    private val LANGUAGES = setOf("en", "ur")

    private const val HOURS = "hours|hour|hrs|hr|ghante|ghantay|ghantey|ghanta|ghnte|ghanty|گھنٹے|گھنٹہ|گھنٹا"
    private const val MINUTES = "minutes|minute|mins|min|mint|minat|منٹ"

    private val NOW = Regex("(?:^|\\s)time$", RegexOption.IGNORE_CASE)
    private val IN_A_WHILE = Regex(
        "(?:^|\\s)in (\\d{1,4}) ?(hours|hour|hrs|hr|minutes|minute|mins|min)$", RegexOption.IGNORE_CASE)
    private val AFTER = Regex(
        "(?:^|\\s)(\\d{1,4}) ?($HOURS|$MINUTES) (?:baad|bad|بعد)$", RegexOption.IGNORE_CASE)
    private val HOUR_WORDS = HOURS.split('|').toSet()

    private val MONTHS = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    /** The time for the words ending [textBeforeCursor] (one space after them is fine). */
    fun match(
        textBeforeCursor: CharSequence,
        language: String,
        is24Hour: Boolean,
        now: Calendar = Calendar.getInstance(),
    ): Match? {
        if (language !in LANGUAGES) return null
        val text = textBeforeCursor.toString().removeSuffix(" ")
        if (text.isEmpty() || text.last().isWhitespace()) return null
        if (NOW.containsMatchIn(text)) {
            val time = clock(now, is24Hour)
            return Match(true, time, time)
        }
        val found = IN_A_WHILE.find(text) ?: AFTER.find(text) ?: return null
        val amount = found.groupValues[1].toInt()
        if (amount == 0) return null
        val hours = found.groupValues[2].lowercase(Locale.ROOT) in HOUR_WORDS
        val then = (now.clone() as Calendar).apply {
            add(if (hours) Calendar.HOUR_OF_DAY else Calendar.MINUTE, amount)
        }
        var time = clock(then, is24Hour)
        // Say which day once it is no longer today.
        if (then.get(Calendar.DAY_OF_YEAR) != now.get(Calendar.DAY_OF_YEAR)
            || then.get(Calendar.YEAR) != now.get(Calendar.YEAR)) {
            time += ", ${then.get(Calendar.DAY_OF_MONTH)} ${MONTHS[then.get(Calendar.MONTH)]}"
        }
        return Match(false, time, "($time)")
    }

    private fun clock(at: Calendar, is24Hour: Boolean): String {
        val hour = at.get(Calendar.HOUR_OF_DAY)
        val minute = at.get(Calendar.MINUTE).toString().padStart(2, '0')
        if (is24Hour) return "${hour.toString().padStart(2, '0')}:$minute"
        val twelve = if (hour % 12 == 0) 12 else hour % 12
        return "$twelve:$minute ${if (hour < 12) "AM" else "PM"}"
    }
}
