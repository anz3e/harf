package org.futo.inputmethod.latin.utils

/**
 * Email addresses typed into any text box: picking them out of the text once typed, and offering
 * them again once their start is being typed.
 *
 * Kept free of Android so it can be unit tested.
 */
object Emails {
    /** Shorter starts would offer an address for too many ordinary words. */
    const val MIN_START = 3

    private val ADDRESS = Regex(
        "[A-Za-z0-9](?:[A-Za-z0-9._%+-]*[A-Za-z0-9_+-])?@(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,}")
    private const val AROUND = "()[]<>{},;:.!?\"'“”‘’"

    /** The characters since the last white space, the part an address would be. */
    fun tokenAtEnd(text: CharSequence): String =
        text.toString().takeLastWhile { !it.isWhitespace() }

    /**
     * The address that ends [textBeforeCursor] (one space or new line after it is fine), or null.
     * [isWholeText] is false when the text was cut off at the front.
     */
    @JvmStatic
    fun typedAt(textBeforeCursor: CharSequence, isWholeText: Boolean): String? {
        var text = textBeforeCursor.toString()
        if (text.lastOrNull()?.isWhitespace() == true) text = text.dropLast(1)
        val token = tokenAtEnd(text)
        if (!isWholeText && token.length == text.length) return null
        val address = token.trim { it in AROUND }
        if (!ADDRESS.matches(address)) return null
        // A lone capital at the start is the keyboard's own, from the start of a sentence
        return if (address.drop(1).none { it.isUpperCase() }) address.lowercase() else address
    }

    /** The known addresses that [token] is the start of, the latest first. */
    fun startingWith(addresses: List<String>, token: String, max: Int = 2): List<String> =
        if (token.length < MIN_START) emptyList()
        else addresses.asSequence()
            .filter { it.length > token.length && it.startsWith(token, ignoreCase = true) }
            .take(max).toList()
}
