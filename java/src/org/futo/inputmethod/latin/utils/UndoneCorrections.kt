package org.futo.inputmethod.latin.utils

/**
 * Autocorrections the user keeps undoing. Once the same word has been turned back from the same
 * correction [LIMIT] times, that correction is only offered on the strip, until the user picks it.
 *
 * Kept free of Android so it can be unit tested.
 */
object UndoneCorrections {
    const val LIMIT = 3
    private const val MAX_PAIRS = 300

    data class Pair(val typed: String, val corrected: String, val times: Int) {
        val isOffOnly: Boolean get() = times >= LIMIT
    }

    private fun same(pair: Pair, typed: String, corrected: String) =
        pair.typed.equals(typed, ignoreCase = true) &&
                pair.corrected.equals(corrected, ignoreCase = true)

    /** One line for each pair, the latest first. */
    fun parse(stored: String): List<Pair> = stored.lineSequence().mapNotNull {
        val parts = it.split('\t')
        if (parts.size != 3) return@mapNotNull null
        Pair(parts[0], parts[1], parts[2].toIntOrNull() ?: return@mapNotNull null)
    }.toList()

    fun format(pairs: List<Pair>): String =
        pairs.joinToString("\n") { "${it.typed}\t${it.corrected}\t${it.times}" }

    private fun plain(word: String) = word.isNotBlank() && '\t' !in word && '\n' !in word

    /** [stored] after [corrected] was undone back to [typed] once more. */
    fun undone(stored: String, typed: String, corrected: String): String {
        if (!plain(typed) || !plain(corrected) || typed.equals(corrected, ignoreCase = true)) {
            return stored
        }
        val pairs = parse(stored)
        val times = (pairs.firstOrNull { same(it, typed, corrected) }?.times ?: 0) + 1
        val latest = Pair(typed.lowercase(), corrected, times.coerceAtMost(LIMIT))
        return format((listOf(latest) + pairs.filterNot { same(it, typed, corrected) })
            .take(MAX_PAIRS))
    }

    /** [stored] without the pair, as when the user picks the correction or removes it. */
    fun forget(stored: String, typed: String, corrected: String): String =
        format(parse(stored).filterNot { same(it, typed, corrected) })

    fun isOfferOnly(stored: String, typed: String, corrected: String): Boolean =
        stored.isNotEmpty() && parse(stored).any { it.isOffOnly && same(it, typed, corrected) }
}
