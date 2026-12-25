package org.futo.inputmethod.latin.utils

/**
 * The user's own word-to-emoji entries. They win over the built-in list and over what was learned;
 * a word with no emojis shows none at all.
 *
 * Kept free of Android so it can be unit tested.
 */
object EmojiEdits {
    fun parse(raw: String): Map<String, List<String>> {
        val words = LinkedHashMap<String, List<String>>()
        for (line in raw.lineSequence()) {
            val parts = line.split('\t')
            if (parts.size != 2 || parts[0].isEmpty()) continue
            words[parts[0]] = parts[1].split(' ').filter { it.isNotEmpty() }
        }
        return words
    }

    fun serialize(words: Map<String, List<String>>): String =
        words.entries.joinToString("\n") { "${it.key}\t${it.value.joinToString(" ")}" }

    /** [text] as one lower-case word, or null when it isn't one. */
    fun cleanWord(text: String): String? = text.trim().lowercase().takeIf { word ->
        word.isNotEmpty() && word.none { it.isWhitespace() } && word.any { it.isLetter() }
    }

    /** The emojis in [text], with or without spaces between them; anything else is left out. */
    fun splitEmojis(text: String): List<String> {
        val points = text.codePoints().toArray()
        val found = LinkedHashSet<String>()
        var i = 0
        while (i < points.size) {
            val start = i
            val first = points[i++]
            val isKeycap = first < 0x80 && points.getOrNull(i).let {
                it == KEYCAP || (it == VARIATION && points.getOrNull(i + 1) == KEYCAP)
            }
            if (!isKeycap && !startsEmoji(first)) continue

            if (isRegional(first) && i < points.size && isRegional(points[i])) i++
            while (i < points.size) {
                if (points[i] == JOINER && i + 1 < points.size && startsEmoji(points[i + 1])) {
                    i += 2
                } else if (attaches(points[i])) {
                    i++
                } else {
                    break
                }
            }
            found.add(String(points, start, i - start))
        }
        return found.toList()
    }

    private const val JOINER = 0x200D
    private const val VARIATION = 0xFE0F
    private const val KEYCAP = 0x20E3

    private fun isRegional(point: Int) = point in 0x1F1E6..0x1F1FF

    private fun attaches(point: Int) = point == VARIATION || point == KEYCAP
        || point in 0x1F3FB..0x1F3FF || point in 0xE0020..0xE007F

    private fun startsEmoji(point: Int) = point in 0x1F000..0x1FAFF || point in 0x2190..0x2BFF
        || point == 0xA9 || point == 0xAE || point == 0x203C || point == 0x2049
        || point == 0x2122 || point == 0x2139 || point == 0x3030 || point == 0x303D
        || point == 0x3297 || point == 0x3299
}
