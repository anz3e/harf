package org.futo.inputmethod.latin.utils

/**
 * Picks emojis for the word being typed, as soon as it is clear which word is meant: the word
 * itself, the word the keyboard expects it to become, the start of a known word ("thum" for
 * thumb) or a one-letter slip from one.
 *
 * [builtIn] is the list that ships with the app, [edits] the user's own entries (see
 * [EmojiEdits]), which always win, and [learned] what was picked while typing (see
 * [EmojiLearning]).
 *
 * Kept free of Android so it can be unit tested.
 */
class EmojiWords(
    builtIn: Map<String, List<String>>,
    private val edits: Map<String, List<String>> = emptyMap(),
    private val learned: EmojiLearning = EmojiLearning(),
) {
    private val words: Map<String, List<String>> = if (edits.isEmpty()) {
        builtIn
    } else {
        edits.filterValues { it.isNotEmpty() } + builtIn.filterKeys { it !in edits }
    }

    /**
     * Emojis for [typed], best first. [predicted] is the word the keyboard would correct or
     * complete it to, [typedIsWord] whether [typed] is already a dictionary word, [fallback] a
     * wider one-emoji-per-word table, [fallbackWords] the words of it that may be matched while
     * half typed or mistyped, and [picks] how often each emoji has been chosen.
     */
    fun suggest(
        typed: String,
        predicted: String? = null,
        typedIsWord: Boolean = true,
        fallback: (String) -> String? = { null },
        picks: (String) -> Int = { 0 },
        limit: Int = MAX,
        fallbackWords: Collection<String> = emptyList(),
    ): List<String> {
        val word = typed.lowercase()
        val found = LinkedHashSet<String>()

        // Emojis of one word: the user's own in their order, otherwise the ones picked for this
        // word first, then the ones picked most anywhere.
        fun add(key: String) {
            val own = edits[key]
            if (own != null) {
                found.addAll(own)
            } else {
                found.addAll(learned.exact(key))
                words[key]?.sortedByDescending(picks)?.let { found.addAll(it) }
            }
        }

        // One- and two-letter words only when they are listed (ok, hi), never half typed.
        add(word)
        // The user's own entry is the whole answer, also when it is "no emoji".
        if (word in edits) return found.take(limit)

        if (word.length >= 3 && word !in FUNCTION_WORDS) {
            val guess = predicted?.lowercase()?.takeIf { it != word }
            val isShortWord = typedIsWord && word.length < 4

            if (!isShortWord) found.addAll(learned.early(word, except = edits.keys))
            if (guess != null) add(guess)

            // A short real word ("man") is taken as itself, not as the start of another.
            if (found.isEmpty() && !isShortWord) {
                words.keys
                    .filter { startsClearly(word, it) }
                    .sortedBy { it.length }
                    .forEach { add(it) }
            }

            if (found.isEmpty() && word.length >= 5 && !typedIsWord) {
                (words.keys + learned.words.keys.filter { it !in edits })
                    .filter { it.length >= 4 && it[0] == word[0] && oneSlip(word, it) }
                    .forEach { add(it) }
            }

            // "Usually for short texts like "it" we really mean the word, not the flag".
            fallback(word)?.let { found.add(it) }
            if (found.isEmpty() && guess != null && guess !in edits
                && (guess.startsWith(word) || oneSlip(word, guess))) {
                fallback(guess)?.let { found.add(it) }
            }
            // With no word predicted, the wider table may be half typed or mistyped too.
            if (found.isEmpty() && guess == null && !typedIsWord && word.length >= 4) {
                val meant = fallbackWords.filter { it !in edits && startsClearly(word, it) }
                    .minByOrNull { it.length }
                    ?: fallbackWords.firstOrNull {
                        word.length >= 5 && it !in edits && it.length >= 4
                            && it[0] == word[0] && oneSlip(word, it)
                    }
                meant?.let(fallback)?.let { found.add(it) }
            }
        }

        return found.take(limit)
    }

    /** At least half of [word] is there. */
    private fun startsClearly(typed: String, word: String) =
        word.startsWith(typed) && typed.length * 2 >= word.length

    companion object {
        const val MAX = 3

        /** Common words that are the start of an emoji word but never mean it. */
        private val FUNCTION_WORDS = setOf(
            "the", "and", "for", "you", "are", "was", "not", "but", "all", "can", "had", "has",
            "her", "his", "him", "how", "its", "let", "may", "now", "one", "our", "out", "see",
            "she", "too", "use", "who", "why", "get", "got", "any", "day", "new", "way",
            "from", "have", "here", "that", "them", "then", "they", "this", "what", "when",
            "with", "will", "your", "some", "more", "very", "just", "like", "been", "were",
            "hai", "hain", "kar", "raha", "rahi", "rahe", "kya", "aur", "mein", "main", "tha",
            "thi", "nahi", "bhi", "koi", "abhi", "kal",
        )

        /** One letter added, dropped, changed or swapped with its neighbour. */
        internal fun oneSlip(a: String, b: String): Boolean {
            if (a == b || kotlin.math.abs(a.length - b.length) > 1) return false
            var i = 0
            while (i < a.length && i < b.length && a[i] == b[i]) i++
            return when {
                a.length == b.length ->
                    a.substring(i + 1) == b.substring(i + 1) ||
                        (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                            a.substring(i + 2) == b.substring(i + 2))
                a.length > b.length -> a.substring(i + 1) == b.substring(i)
                else -> a.substring(i) == b.substring(i + 1)
            }
        }

        fun parse(text: String): EmojiWords = EmojiWords(parseList(text))

        /** The words of the built-in list with their emojis. */
        fun parseList(text: String): Map<String, List<String>> {
            val words = LinkedHashMap<String, List<String>>()
            for (line in text.lineSequence()) {
                val parts = line.trim().split(' ').filter { it.isNotEmpty() }
                if (parts.size < 2 || parts[0].startsWith("#")) continue
                for (word in parts[0].split('|')) words[word] = parts.drop(1)
            }
            return words
        }
    }
}
