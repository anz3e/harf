package org.futo.inputmethod.latin.utils

/**
 * Respells machine-written Roman Urdu the way the user writes it, going by the words and counts in
 * their own dictionary. Roman Urdu has no fixed spelling, so the converter's "kidhar" may well be
 * their "kidhr". A word they already use is left alone unless another spelling of it is far more
 * common in their dictionary.
 *
 * Kept free of Android so it can be unit tested.
 */
class RomanUrduSpelling(
    /** Lowercase word to the word as the user writes it and its dictionary probability. */
    private val words: Map<String, Entry>,
    private val isEnglishWord: (String) -> Boolean = { false },
) {
    data class Entry(val word: String, val probability: Int)

    private val bySpelling = words.values.groupBy { spellingKey(it.word.lowercase()) }
    private val bySound = words.values.groupBy { soundKey(it.word.lowercase()) }

    fun apply(text: String): String =
        if (words.isEmpty()) text else WORD.replace(text) { respell(it.value) }

    private fun respell(word: String): String {
        val lower = word.lowercase()
        if (lower.length < 2) return word
        val own = words[lower]
        val best = if (own != null) {
            // Their word already: only a much more usual spelling of it replaces it.
            // A long and a short vowel may be two words (kam, kaam), and they wrote this one
            val sameWord = bySpelling[spellingKey(lower)].orEmpty()
                .filterNot { onlyVowelLengthApart(lower, it.word.lowercase()) } +
                    listOfNotNull(words[dropLastVowel(lower)]) +
                    ALTERNATIVES.filter { lower in it }.flatten().mapNotNull { words[it] }
            val margin = if (ALTERNATIVES.any { lower in it }) SMALL_MARGIN else LARGE_MARGIN
            sameWord.maxByOrNull { it.probability }
                ?.takeIf { it.probability >= own.probability + margin }
        } else {
            val grouped = ALTERNATIVES.filter { lower in it }.flatten().mapNotNull { words[it] }
            when {
                grouped.isNotEmpty() -> grouped.maxByOrNull { it.probability }
                // An English word in the middle of Urdu speech is already spelled right.
                isEnglishWord(lower) -> null
                else -> bySpelling[spellingKey(lower)]?.filterNot { differentWords(lower, it.word) }
                    ?.maxByOrNull { it.probability }
                    ?: if (lower.length >= 4) {
                        bySound[soundKey(lower)]?.filterNot { differentWords(lower, it.word) }
                            ?.maxByOrNull { it.probability }
                    } else {
                        null
                    }
            }
        } ?: return word

        return if (word.first().isUpperCase()) {
            best.word.replaceFirstChar { it.uppercase() }
        } else {
            best.word
        }
    }

    companion object {
        private val WORD =
            Regex("[${RomanAccents.LETTERS}]+(?:'[${RomanAccents.LETTERS}]+)?")

        /** Probability steps (a log scale up to 250) a spelling must lead by to replace theirs. */
        private const val LARGE_MARGIN = 60
        private const val SMALL_MARGIN = 20

        /** Common words whose spellings differ by habit rather than by any rule. */
        private val ALTERNATIVES = listOf(
            setOf("hai", "ha", "hy"),
            setOf("nahi", "nahin", "nai", "nhi", "nahe"),
            setOf("ye", "yeh"),
            setOf("wo", "woh"),
        )

        /** Short and long vowels that are two words, which must never be turned into each other. */
        private val DIFFERENT_WORDS = listOf(
            "kam" to "kaam", "din" to "deen", "jan" to "jaan", "sal" to "saal", "mal" to "maal",
            "dur" to "door", "mil" to "meel", "kal" to "kaal", "hal" to "haal", "man" to "maan",
            "par" to "paar", "chal" to "chaal", "dam" to "daam", "jal" to "jaal", "rat" to "raat",
            "sir" to "seer", "pir" to "peer", "bal" to "baal", "gal" to "gaal", "nam" to "naam",
            "pul" to "pool", "suna" to "soona", "tal" to "taal", "bara" to "baara",
        ).flatMap { (a, b) -> listOf(a to b, b to a) }.toSet()

        private fun differentWords(spoken: String, own: String) =
            (RomanAccents.remove(spoken) to RomanAccents.remove(own.lowercase())) in DIFFERENT_WORDS

        private fun onlyVowelLengthApart(a: String, b: String): Boolean {
            fun short(w: String) =
                RomanAccents.remove(w).replace("aa", "a").replace("ee", "i").replace("oo", "u")
            return a != b && short(a) == short(b)
        }

        /** Spellings with the same key are the same word: yaar/yar, theek/thik, hoon/hun. */
        internal fun spellingKey(word: String): String =
            squeeze(RomanAccents.remove(word).replace("'", "").replace("ee", "i").replace("oo", "u"))

        /**
         * A looser key for words the user never writes that way: aspiration and short "a" are
         * often left out (kidhar/kidr), and "aya" is also written "ai" (gayab/gaib).
         */
        internal fun soundKey(word: String): String {
            val s = spellingKey(word)
                .replace("aya", "ai")
                .replace("ay", "ai")
                .replace(Regex("([bdgjkprt])h"), "$1")
            if (s.length < 3) return s
            return squeeze(s.first() + s.substring(1, s.length - 1).replace("a", "") + s.last())
        }

        /** kidhar -> kidhr: the short "a" before a final consonant. */
        private fun dropLastVowel(word: String): String {
            val n = word.length
            return if (n >= 5 && word[n - 2] == 'a' && word[n - 1] !in "aeiou" && word[n - 3] !in "aeiou") {
                word.removeRange(n - 2, n - 1)
            } else {
                word
            }
        }

        private fun squeeze(s: String) = buildString {
            for (c in s) if (isEmpty() || last() != c) append(c)
        }
    }
}
