package org.futo.inputmethod.latin.utils

/**
 * Harf: languages can be turned off without removing them. Their layouts move to a second list,
 * which nothing that shows or switches languages reads.
 */
object LanguageToggle {
    data class Lists(val on: Set<String>, val off: Set<String>)

    /** The language of a layout entry such as "ur_PK:KeyboardLayoutSet=urdu:". */
    fun languageOf(entry: String): String = entry.substringBefore(':')

    /** Moves every layout of [language] to the other list. The last language stays on. */
    fun set(lists: Lists, language: String, on: Boolean): Lists {
        val from = if (on) lists.off else lists.on
        val moving = from.filter { languageOf(it) == language }.toSet()
        if (moving.isEmpty()) return lists
        if (!on && moving.size == lists.on.size) return lists

        return if (on) {
            Lists(lists.on + moving, lists.off - moving)
        } else {
            Lists(lists.on - moving, lists.off + moving)
        }
    }
}
