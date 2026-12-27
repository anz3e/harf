package org.futo.inputmethod.latin.utils

import java.util.Calendar
import java.util.Locale

/**
 * Times and dates for time phrases: "time" gives the time now, "in 3 hours" or "30 min baad" the
 * time it will be then, "2 ghanty pehly" the time it was, "3 din baad" that day's date and
 * "shaam 5 bajay" a time on the clock.
 *
 * Words that are also English ("do", "sham", "rat", "sal", "din", "me") only count inside such a
 * phrase. The hard r is written "r" ("derh", "saarhay").
 *
 * Kept free of Android so it can be unit tested.
 */
object TimeWords {
    /**
     * [text] is what the strip shows and [appended] what a tap adds after the words. [dayOffset]
     * is set for a date: how many days ahead, or behind if negative, or about that for months.
     */
    data class Match(
        val isNow: Boolean, val text: String, val appended: String, val dayOffset: Int? = null)

    private val LANGUAGES = setOf("en", "ur")

    private enum class Unit { MINUTES, HOURS, DAYS, WEEKS, MONTHS, YEARS }

    private val UNITS: Map<String, Unit> = buildMap {
        fun unit(unit: Unit, words: String) = words.split('|').forEach { put(it, unit) }
        unit(Unit.MINUTES, "minutes|minute|mins|min|mint|minat|mnt|منٹ")
        unit(Unit.HOURS, "hours|hour|hrs|hr|h|ghante|ghantay|ghantey|ghanta|ghnte|ghanty|ghnty|" +
                "ghanton|gantay|gante|ganta|گھنٹے|گھنٹہ|گھنٹا|گھنٹوں")
        unit(Unit.DAYS, "days|day|din|dino|dinon|dinoun|دن|دنوں")
        unit(Unit.WEEKS, "weeks|week|hafty|hafte|haftay|haftey|hafta|hafton|ہفتے|ہفتہ|ہفتوں")
        unit(Unit.MONTHS, "months|month|mahiny|mahine|mahina|mahinay|maheeny|maheene|maheena|" +
                "maheenay|mahino|mahinon|mahenay|mahene|مہینے|مہینہ|مہینوں|ماہ")
        unit(Unit.YEARS, "years|year|yrs|yr|saal|sal|salon|saalon|سال|سالوں")
    }

    private val NUMBERS: Map<String, Double> = buildMap {
        fun number(value: Double, words: String) = words.split('|').forEach { put(it, value) }
        number(0.5, "half an|aadha|aadhay|aadhe|adha|adhe|آدھا|آدھے")
        number(0.75, "paun|pona|پون|پونا")
        number(1.0, "a|an|one|ek|aik|ik|ایک")
        number(1.25, "sawa|sava|سوا")
        number(1.5, "derh|deerh|dairh|ڈیڑھ")
        number(2.0, "two|do|دو")
        number(2.5, "dhai|dhaai|adhai|ڈھائی")
        number(3.0, "three|teen|tin|تین")
        number(4.0, "four|char|chaar|چار")
        number(5.0, "five|panch|paanch|punj|پانچ")
        number(6.0, "six|chay|che|chhay|chhe|چھ")
        number(7.0, "seven|saat|sat|سات")
        number(8.0, "eight|aath|ath|اٹھ|آٹھ")
        number(9.0, "nine|nau|نو")
        number(10.0, "ten|das|dus|دس")
        number(11.0, "eleven|gyarah|giyara|gyara|گیارہ")
        number(12.0, "twelve|barah|baara|bara|بارہ")
    }

    private fun alternatives(words: Collection<String>) =
        words.sortedByDescending { it.length }.joinToString("|")

    private const val AFTERWARDS = "baad|bad|bd|بعد"
    private const val IN_TIME = "mein|main|mai|me|ma|mn|میں"
    private const val FORWARD =
        "(?:(?:k|ke|kay|کے) )?(?:$AFTERWARDS)(?: (?:$IN_TIME))?|later|from now|$IN_TIME|tak|تک"
    private const val BACKWARD =
        "pehly|pehle|pehlay|pehley|pahle|pahly|pahlay|phly|phle|phlay|پہلے|ago|back|before"

    private val NOW = Regex("(?:^|\\s)time$", RegexOption.IGNORE_CASE)

    private val DURATION = Regex(
        "(?:^|\\s)(in |after |within )?" +
                "(?:(\\d{1,4}(?:\\.\\d{1,2})?) ?|(${alternatives(NUMBERS.keys)}) )" +
                "(${alternatives(UNITS.keys)})" +
                "(?: (?:($FORWARD)|($BACKWARD)))?$",
        RegexOption.IGNORE_CASE)

    private const val SUBAH = "subah|subha|suba|subh|sawere|savere|صبح"
    private const val DOPAHAR = "dopahar|dopaher|dopehar|dopeher|dophar|dupehar|دوپہر"
    private const val SHAAM = "shaam|sham|شام"
    private const val RAAT = "raat|rat|رات"
    private const val PART = "$SUBAH|$DOPAHAR|$SHAAM|$RAAT"

    private val CLOCK = Regex(
        "(?:^|\\s)(?:($PART)(?: (?:ko|k|ke|kay|کو|کے))? )?" +
                "(?:(?:(sawa|sava|سوا)|(saarhay|saarhe|saarhey|sarhay|sarhe|sarhey|ساڑھے)|" +
                "(paunay|paune|pauney|ponay|pone|پونے)) )?" +
                "(?:(\\d{1,2})(?::([0-5]\\d))? ?|(${alternatives(NUMBERS.keys)}) )" +
                "(?:bajay|bajy|baje|bajey|bje|bjy|bajjay|بجے)" +
                "(?: ($PART))?(?: (?:ko|tak|pe|par|کو|تک|پر))?$",
        RegexOption.IGNORE_CASE)

    private val MONTHS = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    // Urdu and Arabic digits as the usual ones, so that "۲" counts like "2"
    private fun plainDigits(text: String) = buildString {
        for (c in text) append(
            when (c) {
                in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
                in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                '\u066B' -> '.'
                else -> c
            }
        )
    }

    /** The time for the words ending [textBeforeCursor] (one space after them is fine). */
    fun match(
        textBeforeCursor: CharSequence,
        language: String,
        is24Hour: Boolean,
        now: Calendar = Calendar.getInstance(),
    ): Match? {
        if (language !in LANGUAGES) return null
        // Only the end matters, and a long text needn't be searched
        val text = RomanAccents.remove(
            plainDigits(textBeforeCursor.takeLast(80).toString().removeSuffix(" ")))
        if (text.isEmpty() || text.last().isWhitespace()) return null
        if (NOW.containsMatchIn(text)) {
            val time = clock(now, is24Hour)
            return Match(true, time, time)
        }
        CLOCK.find(text)?.let { return onClock(it, is24Hour, now) }
        return DURATION.find(text)?.let { after(it, is24Hour, now) }
    }

    private fun after(found: MatchResult, is24Hour: Boolean, now: Calendar): Match? {
        val (prefix, digits, word, unitWord, forward, backward) = found.destructured
        if (prefix.isEmpty() && forward.isEmpty() && backward.isEmpty()) return null
        val amount = if (digits.isNotEmpty()) digits.toDouble()
        else NUMBERS[word.lowercase(Locale.ROOT)] ?: return null
        if (amount == 0.0) return null
        val unit = UNITS[unitWord.lowercase(Locale.ROOT)] ?: return null
        val sign = if (backward.isEmpty()) 1 else -1
        val urdu = unitWord.any { it in '\u0600'..'\u06FF' }

        if (unit == Unit.MINUTES || unit == Unit.HOURS) {
            val minutes = Math.round(amount * if (unit == Unit.HOURS) 60 else 1).toInt()
            val then = (now.clone() as Calendar).apply { add(Calendar.MINUTE, sign * minutes) }
            var time = clock(then, is24Hour)
            // Say which day once it is no longer today.
            if (then.get(Calendar.DAY_OF_YEAR) != now.get(Calendar.DAY_OF_YEAR)
                || then.get(Calendar.YEAR) != now.get(Calendar.YEAR)) {
                time += ", ${then.get(Calendar.DAY_OF_MONTH)} ${MONTHS[then.get(Calendar.MONTH)]}"
            }
            return Match(false, time, "($time)")
        }

        // There is no date for half a day or a month and a half
        if (amount != Math.floor(amount)) return null
        val count = sign * amount.toInt()
        if (unit == Unit.YEARS) {
            val year = (now.get(Calendar.YEAR) + count).toString()
            return Match(false, year, "($year)", 365 * count)
        }
        val day = (now.clone() as Calendar).apply {
            when (unit) {
                Unit.DAYS -> add(Calendar.DAY_OF_MONTH, count)
                Unit.WEEKS -> add(Calendar.DAY_OF_MONTH, 7 * count)
                else -> add(Calendar.MONTH, count)
            }
        }
        val days = count * when (unit) { Unit.DAYS -> 1; Unit.WEEKS -> 7; else -> 30 }
        val date = DateWords.Match(days, DateWords.format(day, 0, urdu))
        return Match(false, date.text, date.appended, days)
    }

    private fun onClock(found: MatchResult, is24Hour: Boolean, now: Calendar): Match? {
        val groups = found.groupValues
        val part = groups[1].ifEmpty { groups[8] }.lowercase(Locale.ROOT)
        val word = groups[7].lowercase(Locale.ROOT)
        var hour: Int
        var minute = groups[6].toIntOrNull() ?: 0
        if (word.isEmpty()) {
            hour = groups[5].toInt()
        } else {
            val value = NUMBERS[word] ?: return null
            // "derh bajay" is half past one, "dhai bajay" half past two
            if (value == 1.5 || value == 2.5) minute = 30
            else if (value != Math.floor(value)) return null
            hour = value.toInt()
        }
        if (hour !in 0..23) return null
        when {
            groups[2].isNotEmpty() -> minute = 15
            groups[3].isNotEmpty() -> minute = 30
            groups[4].isNotEmpty() -> {
                minute = 45
                hour = if (hour == 1) 12 else hour - 1
                if (hour < 0) return null
            }
        }

        val at = (now.clone() as Calendar).apply {
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
        }
        val half = hour % 12
        at.set(Calendar.HOUR_OF_DAY, when {
            hour > 12 || hour == 0 -> hour
            part.isNotEmpty() && part in SUBAH.split('|') -> half
            part.isNotEmpty() && part in DOPAHAR.split('|') -> half + 12
            part.isNotEmpty() && part in SHAAM.split('|') -> half + 12
            // Night runs from the evening into the small hours
            part.isNotEmpty() -> if (hour == 12 || half < 5) half else half + 12
            else -> nextOnClock(half, minute, now)
        })
        val time = clock(at, is24Hour)
        return Match(false, time, "($time)")
    }

    /** The hour of the day when a clock next shows [half] (0 for twelve) and [minute]. */
    private fun nextOnClock(half: Int, minute: Int, now: Calendar): Int {
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return listOf(half, half + 12).firstOrNull { it * 60 + minute > nowMinutes } ?: half
    }

    private fun clock(at: Calendar, is24Hour: Boolean): String {
        val hour = at.get(Calendar.HOUR_OF_DAY)
        val minute = at.get(Calendar.MINUTE).toString().padStart(2, '0')
        if (is24Hour) return "${hour.toString().padStart(2, '0')}:$minute"
        val twelve = if (hour % 12 == 0) 12 else hour % 12
        return "$twelve:$minute ${if (hour < 12) "AM" else "PM"}"
    }
}
