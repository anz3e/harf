package org.futo.inputmethod.latin.utils

/**
 * Best-effort Urdu script -> Roman Urdu, for voice dictation while the ur_Latn subtype is active.
 *
 * Urdu omits short vowels, so a pure letter map produces vowel-poor spellings. Frequent words
 * therefore come from a small override table using the spellings people actually type, and the
 * letter map is the fallback for everything else.
 */
object UrduTransliteration {

    private val COMMON = mapOf(
        "کیا" to "kya", "ہے" to "hai", "ہیں" to "hain", "میں" to "main", "نہیں" to "nahi",
        "اور" to "aur", "کا" to "ka", "کی" to "ki", "کے" to "ke", "کو" to "ko", "سے" to "se",
        "یہ" to "ye", "وہ" to "wo", "تھا" to "tha", "تھی" to "thi", "تھے" to "the",
        "ایک" to "ek", "بھی" to "bhi", "کہ" to "ke", "پر" to "par", "اس" to "is", "ہو" to "ho",
        "تو" to "to", "کیوں" to "kyun", "کہاں" to "kahan", "کب" to "kab", "کچھ" to "kuch",
        "بہت" to "bohat", "اچھا" to "acha", "اچھی" to "achi", "ٹھیک" to "theek", "آپ" to "aap",
        "ہم" to "hum", "میرا" to "mera", "میری" to "meri", "میرے" to "mere", "آج" to "aaj",
        "کل" to "kal", "اب" to "ab", "کریں" to "karein", "کرو" to "karo", "کرنا" to "karna",
        "ہوا" to "hua", "ہوئی" to "hui", "رہا" to "raha", "رہی" to "rahi", "رہے" to "rahe",
        "جی" to "ji", "نہ" to "na", "ہاں" to "haan", "کیسے" to "kaise", "کیسا" to "kaisa",
        "کون" to "kaun", "یہاں" to "yahan", "وہاں" to "wahan", "ابھی" to "abhi", "پھر" to "phir",
        "بعد" to "baad", "پہلے" to "pehle", "لیے" to "liye", "لئے" to "liye", "دیا" to "diya",
        "دی" to "di", "دے" to "de", "گیا" to "gaya", "گئی" to "gayi", "گئے" to "gaye",
        "لگا" to "laga", "رکھا" to "rakha", "بات" to "baat", "کام" to "kaam", "دن" to "din",
        "رات" to "raat", "گھر" to "ghar", "پانی" to "pani", "کھانا" to "khana", "لوگ" to "log",
        "دوست" to "dost", "بھائی" to "bhai", "سلام" to "salam", "شکریہ" to "shukriya",
        "مبارک" to "mubarak", "خدا" to "khuda", "اللہ" to "allah", "پاکستان" to "pakistan",
        "اردو" to "urdu", "انگریزی" to "angrezi", "فون" to "phone", "میسج" to "message",
        "بھیج" to "bhej", "بھیجو" to "bhejo", "بتاؤ" to "batao", "بتائیں" to "batayein",
        "سکتا" to "sakta", "سکتی" to "sakti", "چاہیے" to "chahiye", "چاہیئے" to "chahiye",
        "ہوگا" to "hoga", "ہوگی" to "hogi", "کروں" to "karun",
        "جاؤ" to "jao", "آؤ" to "aao", "دیکھو" to "dekho", "سنو" to "suno", "پتہ" to "pata",
        "سوال" to "sawal", "جواب" to "jawab", "وقت" to "waqt", "پیسہ" to "paisa", "پیسے" to "paise",
        "نام" to "naam", "کتاب" to "kitaab", "پڑھو" to "parho", "لکھو" to "likho",
        "اچھے" to "ache", "بڑا" to "bara", "بڑی" to "bari", "چھوٹا" to "chhota",
    )

    private const val DO_CHASHMI_HE = '\u06BE'

    private val SINGLE: Map<Char, String> = mapOf(
        'ا' to "a", 'آ' to "aa", 'ب' to "b", 'پ' to "p", 'ت' to "t", 'ٹ' to "t",
        'ث' to "s", 'ج' to "j", 'چ' to "ch", 'ح' to "h", 'خ' to "kh", 'د' to "d",
        'ڈ' to "d", 'ذ' to "z", 'ر' to "r", 'ڑ' to "r", 'ز' to "z", 'ژ' to "zh",
        'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "z", 'ط' to "t", 'ظ' to "z",
        'ع' to "a", 'غ' to "gh", 'ف' to "f", 'ق' to "q", 'ک' to "k", 'گ' to "g",
        'ل' to "l", 'م' to "m", 'ن' to "n", 'ں' to "n", 'و' to "o", 'ہ' to "h",
        'ھ' to "h", 'ء' to "", 'ئ' to "i", 'ؤ' to "o", 'أ' to "a", 'إ' to "i",
        'ی' to "i", 'ے' to "e", 'ۓ' to "e", 'ٰ' to "", '٫' to "",
    )

    private val ASPIRATED: Map<Char, String> = mapOf(
        'ب' to "bh", 'پ' to "ph", 'ت' to "th", 'ٹ' to "th", 'ج' to "jh", 'چ' to "chh",
        'د' to "dh", 'ڈ' to "dh", 'ڑ' to "rh", 'ک' to "kh", 'گ' to "gh", 'ل' to "lh",
        'م' to "mh", 'ن' to "nh", 'و' to "wh", 'ی' to "yh",
    )

    private fun isDiacritic(c: Char): Boolean =
        c == '\u0640' || c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED'

    private fun isUrduLetter(c: Char): Boolean =
        c in '\u0620'..'\u063F' || c in '\u0641'..'\u064A' || c in '\u066E'..'\u06D3' ||
            c == '\u06D5' || c == '\u06EE' || c == '\u06EF' || c in '\u06FA'..'\u06FF' ||
            isDiacritic(c)

    private fun mapPunctOrDigit(c: Char): Char? = when (c) {
        '\u060C' -> ','
        '\u061B' -> ';'
        '\u061F' -> '?'
        '\u06D4' -> '.'
        in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
        in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
        else -> null
    }

    private fun normalizeWord(word: String): String {
        val out = StringBuilder(word.length)
        for (c in word) {
            if (isDiacritic(c)) continue
            out.append(when (c) {
                '\u064A', '\u0649' -> 'ی'
                '\u0643' -> 'ک'
                '\u0629', '\u06C0' -> 'ہ'
                else -> c
            })
        }
        return out.toString()
    }

    private fun transliterateWord(word: String): String {
        val normalized = normalizeWord(word)
        if (normalized.isEmpty()) return ""
        COMMON[normalized]?.let { return it }

        val out = StringBuilder()
        var i = 0
        while (i < normalized.length) {
            val c = normalized[i]

            // Aspirated consonant: consonant + do-chashmi he.
            if (i + 1 < normalized.length && normalized[i + 1] == DO_CHASHMI_HE) {
                val aspirated = ASPIRATED[c]
                if (aspirated != null) {
                    out.append(aspirated)
                    i += 2
                    continue
                }
            }

            val mapped = SINGLE[c]
            if (mapped != null) {
                when (c) {
                    // Word-initial waw / yeh are consonants, medial/final ones are vowels.
                    'و' -> out.append(if (i == 0) "w" else "o")
                    'ی' -> out.append(if (i == 0 && normalized.length > 1) "y" else "i")
                    // Final heh is the short "a" ending (کمرہ -> kamra) more often than "h".
                    'ہ' -> out.append(if (i == normalized.length - 1 && normalized.length > 1) "a" else "h")
                    else -> out.append(mapped)
                }
            } else if (!isUrduLetter(c)) {
                out.append(c)
            }
            i++
        }
        return out.toString()
    }

    /** Romanise a whole string, mapping Urdu punctuation/digits to ASCII and leaving Latin untouched. */
    fun toRoman(text: String): String {
        if (text.none { isUrduLetter(it) || mapPunctOrDigit(it) != null }) return text
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            if (isUrduLetter(text[i])) {
                var j = i
                while (j < text.length && isUrduLetter(text[j])) j++
                out.append(transliterateWord(text.substring(i, j)))
                i = j
            } else {
                out.append(mapPunctOrDigit(text[i]) ?: text[i])
                i++
            }
        }
        return out.toString()
    }
}
