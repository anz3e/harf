package org.futo.inputmethod.latin.utils

/** Long press choices for the digits, shared by the number row and the Harf layouts. */
object HarfNumberKeys {
    /** What each digit offers besides itself. No subscripts. */
    val extras: Map<String, List<String>> = mapOf(
        "1" to listOf("¹", "½", "⅓", "¼", "⅛"),
        "2" to listOf("²", "⅔", "⅖"),
        "3" to listOf("³", "¾", "⅗", "⅜"),
        "4" to listOf("⁴", "⅘"),
        "5" to listOf("⁵", "⅚", "⅝"),
        "6" to listOf("⁶"),
        "7" to listOf("⁷", "⅞"),
        "8" to listOf("⁸"),
        "9" to listOf("⁹"),
        "0" to listOf("⁰", "°", "ⁿ"),
    )

    /** A letter's long press list without the digit it starts with and that digit's extras. */
    fun withoutNumbers(moreKeys: List<String>): List<String> {
        val numbers = extras[moreKeys.firstOrNull()] ?: return moreKeys
        return moreKeys.drop(1).dropWhile { it in numbers }
    }
}
