package org.futo.inputmethod.latin.utils

/** Splitting and checking around the model, kept free of Android so it can be unit tested. */
object UrduRomanText {
    /** Longest piece handed to the model at once; it was trained on short sentences. */
    const val MAX_WORDS = 20
    private const val SHORTEST_SPLIT = 4

    private val breaks = Regex("[\\u06D4\\u061F\\u060C\\u061B.?!,;:\\n]+")

    private fun hasUrdu(s: String) = s.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }

    /**
     * Converts the Urdu parts of [text] one clause at a time with [model], keeping punctuation and
     * Latin-only parts, and uses the word table for any clause where [model] gives nothing or an
     * answer whose length doesn't fit the input.
     */
    suspend fun convert(text: String, model: suspend (String) -> String?): String {
        if (!hasUrdu(text)) return UrduTransliteration.toRoman(text)

        val out = StringBuilder()
        var last = 0
        for (m in breaks.findAll(text)) {
            out.append(convertClause(text.substring(last, m.range.first), model))
            out.append(UrduTransliteration.toRoman(m.value))
            last = m.range.last + 1
        }
        out.append(convertClause(text.substring(last), model))
        return out.toString()
    }

    private suspend fun convertClause(clause: String, model: suspend (String) -> String?): String {
        if (!hasUrdu(clause)) return UrduTransliteration.toRoman(clause)

        val lead = clause.takeWhile { it.isWhitespace() }
        val trail = clause.takeLastWhile { it.isWhitespace() }
        val words = clause.trim().split(Regex("\\s+"))

        val converted = ArrayList<String>()
        for (chunk in words.chunked(MAX_WORDS)) {
            converted.add(convertWords(chunk, model))
        }
        return lead + converted.joinToString(" ") + trail
    }

    /** A piece the model can't do whole, such as one with rare words, is tried again in halves. */
    private suspend fun convertWords(words: List<String>, model: suspend (String) -> String?): String {
        val input = words.joinToString(" ")
        val result = model(input)?.trim()
        if (result != null && plausible(words.size, result)) return result
        if (words.size < SHORTEST_SPLIT) return UrduTransliteration.toRoman(input)

        val half = words.size / 2
        return convertWords(words.subList(0, half), model) + " " +
                convertWords(words.subList(half, words.size), model)
    }

    /** Rejects answers that dropped or invented a lot of words, which means the model went astray. */
    internal fun plausible(inputWords: Int, result: String): Boolean {
        if (result.isEmpty() || hasUrdu(result)) return false
        val n = result.split(Regex("\\s+")).size
        // At most one word in five may go missing, or one of a short piece
        return n >= inputWords - maxOf(1, inputWords / 5) && n <= inputWords * 2 + 2
    }
}
