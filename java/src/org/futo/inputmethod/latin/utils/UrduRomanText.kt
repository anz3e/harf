package org.futo.inputmethod.latin.utils

/** Splitting and checking around the model, kept free of Android so it can be unit tested. */
object UrduRomanText {
    /** Longest piece handed to the model at once; it was trained on short sentences. */
    const val MAX_WORDS = 20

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
            val input = chunk.joinToString(" ")
            val result = model(input)?.trim()
            converted.add(if (result != null && plausible(chunk.size, result)) result else UrduTransliteration.toRoman(input))
        }
        return lead + converted.joinToString(" ") + trail
    }

    /** Rejects answers that dropped or invented a lot of words, which means the model went astray. */
    internal fun plausible(inputWords: Int, result: String): Boolean {
        if (result.isEmpty() || hasUrdu(result)) return false
        val n = result.split(Regex("\\s+")).size
        return n * 2 >= inputWords && n <= inputWords * 2 + 2
    }
}
