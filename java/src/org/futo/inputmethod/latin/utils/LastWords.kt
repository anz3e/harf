package org.futo.inputmethod.latin.utils

/**
 * The word the cursor is right after, with at most one space between, and the word before that.
 * This is what the strip still knows once space has been pressed.
 */
object LastWords {
    data class Words(val last: String, val previous: String?, val earlier: String? = null)

    private fun isWordChar(c: Char) = c.isLetterOrDigit() || c == '\'' || c == '’'
            || Character.getType(c) == Character.NON_SPACING_MARK.toInt()
            || Character.getType(c) == Character.COMBINING_SPACING_MARK.toInt()

    fun of(textBeforeCursor: CharSequence): Words? {
        val text = textBeforeCursor.toString().removeSuffix(" ")
        val last = text.takeLastWhile(::isWordChar)
        if (last.isEmpty()) return null
        val rest = text.dropLast(last.length)
        val previous = wordBefore(rest)
        val earlier = previous?.let { wordBefore(rest.trimEnd(' ').dropLast(it.length)) }
        return Words(last, previous, earlier)
    }

    private fun wordBefore(text: String): String? =
        if (text.endsWith(' ')) {
            text.trimEnd(' ').takeLastWhile(::isWordChar).ifEmpty { null }
        } else {
            null
    }
}
