package org.futo.inputmethod.latin.utils

/**
 * Where contact names go among the suggestions: a name that is being typed comes before the
 * ordinary words, except when the best word is what was typed or is about to replace it. Then the
 * name comes right after, so names never get in the way of a correction.
 *
 * Kept free of Android so it can be unit tested.
 */
object ContactRanking {
    /** At most this many names move up, so ordinary words still show. */
    const val MAX_PROMOTED = 2

    /** Whether [name] is what [typed] is the start of, in upper or lower case. */
    fun isCompletion(typed: String, name: String): Boolean =
        typed.length >= 2 && name.length > typed.length && name.startsWith(typed, ignoreCase = true)

    /**
     * New scores for names with [nameScores], best first. [topWord] is the best ordinary word,
     * with [topScore], and [topReplaces] whether it would be put in place of [typed].
     */
    fun scores(
        typed: String,
        nameScores: List<Int>,
        topWord: String?,
        topScore: Int,
        topReplaces: Boolean,
    ): List<Int> {
        if (topWord == null) return nameScores
        val staysFirst = topReplaces || topWord.equals(typed, ignoreCase = true)
        val promoted = minOf(nameScores.size, MAX_PROMOTED)
        return nameScores.mapIndexed { i, score ->
            when {
                i >= promoted -> score
                staysFirst -> (topScore.toLong() - 1 - i).coerceAtLeast(Int.MIN_VALUE.toLong()).toInt()
                else -> maxOf(score.toLong(), topScore.toLong() + promoted - i)
                    .coerceAtMost(Int.MAX_VALUE.toLong() - i).toInt()
            }
        }
    }
}
