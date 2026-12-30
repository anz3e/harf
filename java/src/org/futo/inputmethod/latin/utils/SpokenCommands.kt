package org.futo.inputmethod.latin.utils

/**
 * Turns spoken commands in a dictation, such as "new line" or "comma", into the line break or mark
 * itself. English and Urdu words. A dictation in Urdu script gets Urdu marks, which the converter
 * turns into plain ones for Roman Urdu.
 *
 * Kept free of Android so it can be unit tested.
 */
object SpokenCommands {
    private enum class Kind(val latin: String, val urdu: String, val words: List<String>) {
        PARAGRAPH("\n\n", "\n\n", listOf("new paragraph", "نیا پیراگراف", "نیو پیراگراف")),
        LINE("\n", "\n", listOf(
            "new line", "newline", "next line", "نئی لائن", "نیو لائن", "نئی سطر", "اگلی لائن")),
        COMMA(",", "\u060C", listOf("comma", "کوما", "کاما", "کومہ")),
        STOP(".", "\u06D4", listOf("full stop", "فل سٹاپ", "فل اسٹاپ", "ختمہ")),
        QUESTION("?", "\u061F", listOf("question mark", "کوئسچن مارک", "سوالیہ نشان")),
        EXCLAMATION("!", "!", listOf("exclamation mark", "exclamation point", "فجائیہ نشان")),
    }

    private const val MARKS = ",.;:!?\u060C\u061B\u061F\u06D4"

    /** Left before a line break by the recogniser, hearing the command as part of the sentence. */
    private const val PAUSES = ",;:\u060C\u061B"

    private val byWords = Kind.entries.flatMap { kind -> kind.words.map { it to kind } }.toMap()

    private val commands = Regex(
        "(?<![\\p{L}\\p{M}\\p{N}])(" +
            byWords.keys.sortedByDescending { it.length }
                .joinToString("|") { it.replace(" ", "[\\s-]+") } +
            ")(?![\\p{L}\\p{M}\\p{N}])",
        RegexOption.IGNORE_CASE
    )

    private val gaps = Regex("[\\s-]+")

    fun apply(text: String): String {
        if (!commands.containsMatchIn(text)) return text
        val urdu = text.any { it in '\u0620'..'\u06D3' }
        val out = StringBuilder()
        var last = 0
        var capital = false

        fun append(piece: String) {
            // What the recogniser put around the command word goes with it
            var words = piece.trim { it.isWhitespace() }
            if (last > 0) words = words.trimStart { it in MARKS || it.isWhitespace() }
            if (words.isEmpty()) return
            if (out.isNotEmpty() && !out.last().isWhitespace()) out.append(' ')
            out.append(if (capital) words.replaceFirstChar { it.uppercase() } else words)
        }

        for (match in commands.findAll(text)) {
            append(text.substring(last, match.range.first))
            last = match.range.last + 1
            val kind = byWords.getValue(match.value.lowercase().replace(gaps, " "))
            val lineBreak = kind == Kind.LINE || kind == Kind.PARAGRAPH
            val drop = if (lineBreak) PAUSES else MARKS
            while (out.isNotEmpty() && (out.last() in drop || out.last() == ' ')) {
                out.setLength(out.length - 1)
            }
            out.append(if (urdu) kind.urdu else kind.latin)
            capital = kind != Kind.COMMA
        }
        append(text.substring(last))
        return out.toString()
    }
}
