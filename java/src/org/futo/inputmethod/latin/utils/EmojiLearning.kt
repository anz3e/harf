package org.futo.inputmethod.latin.utils

/**
 * Which emojis were picked for which typed word, and how early that makes them show: every pick
 * after the first brings an emoji one letter forward, down to [MIN_LETTERS] letters. Picked three
 * times for "facep", 🤦 shows from "fac".
 *
 * Kept free of Android so it can be unit tested.
 */
class EmojiLearning(val words: Map<String, Map<String, Int>> = emptyMap()) {

    /** Emojis picked for exactly [word], most picked first. */
    fun exact(word: String): List<String> = words[word]?.byCount() ?: emptyList()

    /**
     * Emojis picked for longer words that start with [typed] and have been picked often enough to
     * show already. Words in [except] don't count.
     */
    fun early(typed: String, except: Set<String> = emptySet()): List<String> {
        if (typed.length < MIN_LETTERS) return emptyList()
        val total = LinkedHashMap<String, Int>()
        val shortest = HashMap<String, Int>()
        for ((word, emojis) in words) {
            if (word.length <= typed.length || word in except || !word.startsWith(typed)) continue
            for ((emoji, count) in emojis) {
                total[emoji] = (total[emoji] ?: 0) + count
                shortest[emoji] = minOf(shortest[emoji] ?: word.length, word.length)
            }
        }
        return total.filter { (emoji, count) ->
            typed.length >= shortest.getValue(emoji) - (count - 1)
        }.byCount()
    }

    /** This with one more pick of [emoji] for [typedWord]; the same if the word can't be learned. */
    fun plus(typedWord: String, emoji: String): EmojiLearning {
        val word = normalize(typedWord) ?: return this
        if (emoji.isBlank() || emoji.any { it.isWhitespace() || it == '=' }) return this

        // Re-added last, so that the words used longest ago are the first to go.
        val updated = LinkedHashMap(words)
        val counts = updated.remove(word).orEmpty()
        updated[word] = counts + (emoji to minOf((counts[emoji] ?: 0) + 1, MAX_COUNT))
        while (updated.size > MAX_WORDS) {
            val oldest = updated.entries.take(updated.size - 1)
                .minByOrNull { it.value.values.sum() } ?: break
            updated.remove(oldest.key)
        }
        return EmojiLearning(updated)
    }

    fun minus(word: String) = EmojiLearning(words - word.lowercase())

    fun serialize(): String = words.entries.joinToString("\n") { (word, emojis) ->
        word + "\t" + emojis.entries.joinToString(" ") { "${it.key}=${it.value}" }
    }

    companion object {
        const val MIN_LETTERS = 3
        private const val MAX_LETTERS = 24
        private const val MAX_WORDS = 500
        private const val MAX_COUNT = 1000

        private fun Map<String, Int>.byCount() =
            entries.sortedByDescending { it.value }.map { it.key }

        /** Only plain words are learned: no numbers, addresses or codes. */
        private fun normalize(word: String): String? = word.trim().lowercase().takeIf {
            it.length in MIN_LETTERS..MAX_LETTERS && it.all { c ->
                c.isLetter() || c == '\'' || Character.getType(c) == Character.NON_SPACING_MARK.toInt()
            }
        }

        fun parse(raw: String): EmojiLearning {
            val words = LinkedHashMap<String, Map<String, Int>>()
            for (line in raw.lineSequence()) {
                val parts = line.split('\t')
                if (parts.size != 2) continue
                val emojis = LinkedHashMap<String, Int>()
                for (item in parts[1].split(' ')) {
                    val count = item.substringAfterLast('=', "").toIntOrNull() ?: continue
                    val emoji = item.substringBeforeLast('=')
                    if (emoji.isNotEmpty() && count > 0) emojis[emoji] = count
                }
                if (parts[0].isNotEmpty() && emojis.isNotEmpty()) words[parts[0]] = emojis
            }
            return EmojiLearning(words)
        }
    }
}
