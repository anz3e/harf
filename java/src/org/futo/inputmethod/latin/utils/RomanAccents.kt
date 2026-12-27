package org.futo.inputmethod.latin.utils

/** The accented Roman Urdu letters, ŕ ṭ ḍ ń, and the plain ones under them. */
object RomanAccents {
    private const val ACCENTED = "ŔŕṬṭḌḍŃń"
    private const val PLAIN = "RrTtDdNn"

    /** Every letter these words are written with, for a regular expression. */
    const val LETTERS = "A-Za-z$ACCENTED"

    fun remove(text: String): String =
        if (text.none { it in ACCENTED }) text
        else buildString {
            for (c in text) append(ACCENTED.indexOf(c).let { if (it >= 0) PLAIN[it] else c })
        }
}
