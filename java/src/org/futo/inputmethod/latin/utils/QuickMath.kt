package org.futo.inputmethod.latin.utils

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Works out sums typed in a text field once "=" is typed: "2+2=" gives "4".
 *
 * Knows + - × ÷ (also * / x and −), brackets, decimals, thousands and lakh commas, currency marks
 * such as "Rs" and "$" in front of a number, and %. After + or - a
 * percentage is taken of what comes before it, like on a pocket calculator: 200+10% is 220.
 *
 * Kept free of Android so it can be unit tested.
 */
object QuickMath {
    /** How much text before the cursor is worth passing to [resultFor]. */
    const val LOOKBACK = 600

    private const val MAX_DECIMALS = 8
    private const val MAX_WHOLE_DIGITS = 18
    private const val MAX_NUMBER_LENGTH = 30
    private const val MAX_DEPTH = 20

    private val PRECISION = MathContext(40, RoundingMode.HALF_EVEN)
    private val THOUSANDS = Regex("\\d{1,3}(,\\d{3})+(\\.\\d+)?")
    private val LAKHS = Regex("\\d{1,2}(,\\d{2})+,\\d{3}(\\.\\d+)?")
    private val CURRENCY = Regex(
        "((?<![\\p{L}\\p{N}])(Rs\\.?|PKR|AED|USD|SAR|INR)|(?<![\\p{L}])[$€£¥₨₹]) ?(?=\\p{Nd})",
        RegexOption.IGNORE_CASE)
    private val PLAIN = Regex("(\\d+(\\.\\d*)?|\\.\\d+)")

    // Written like sums, never meant as one.
    private val DAY_MONTH_YEAR = Regex("([12]?\\d|3[01])([-/])(1[0-2]|\\d)\\2(19|20)\\d\\d")
    private val YEAR_MONTH_DAY = Regex("(19|20)\\d\\d([-/])(1[0-2]|\\d)\\2([12]?\\d|3[01])")
    private val PHONE_NUMBER = Regex("\\d{3}-\\d{3}-\\d{4}")

    /**
     * The answer to the sum that ends [textBeforeCursor], or null when it doesn't end in a sum
     * followed by "=" (an automatic space after it is fine).
     */
    fun resultFor(textBeforeCursor: CharSequence): String? {
        // Text that fills the window may have been cut, so a sum reaching its start has no answer
        val cut = textBeforeCursor.length >= LOOKBACK
        val text = textBeforeCursor.toString().removeSuffix(" ").replace(CURRENCY, "")
        if (!text.endsWith('=')) return null
        val raw = lastExpression(text.dropLast(1), cut) ?: return null
        val expression = normalize(raw)
        if (DAY_MONTH_YEAR.matches(expression) || YEAR_MONTH_DAY.matches(expression)
            || PHONE_NUMBER.matches(expression)) return null
        val value = Parser(expression).parse() ?: return null
        val result = format(value) ?: return null
        // Answer in the digits the sum was written in.
        val zero = raw.firstOrNull { it.isDigit() }?.let { it - Character.digit(it, 10) } ?: '0'
        return if (zero == '0') result
        else result.map { if (it in '0'..'9') zero + (it - '0') else it }.joinToString("")
    }

    /** The longest run of sum-like text at the end of [text], if it stands on its own. */
    private fun lastExpression(text: String, cut: Boolean): String? {
        var start = text.length
        while (start > 0) {
            val c = text[start - 1]
            val before = text.getOrNull(start - 2)
            val after = text.getOrNull(start)
            val belongs = when {
                c.isDigit() -> true
                c in "()+*/%٪×÷-−–" -> true
                c == '.' -> after?.isDigit() == true
                c == ',' -> after?.isDigit() == true && before?.isDigit() == true
                c == 'x' || c == 'X' -> isTimesSign(text, start - 1)
                // "in 2026 5+5=": a space between two numbers is where the sum starts.
                c == ' ' -> !(endsValue(lastSolid(text, start - 1)) && startsValue(nextSolid(text, start)))
                else -> false
            }
            if (!belongs) break
            start--
        }
        if (cut && start == 0) return null

        // Part of something longer, such as a link, a code or "a+1=".
        val attachedTo = text.getOrNull(start - 1)
        if (attachedTo != null && attachedTo != '=' && start < text.length && text[start] != ' '
            && !attachedTo.isWhitespace() && attachedTo !in OPENERS) return null

        var expression = text.substring(start).trim()
        // "Total - 5+3=": a dash with a space after it belongs to the words before it.
        if (attachedTo != null && expression.length > 1 && expression[0] in "-−–" && expression[1] == ' ') {
            expression = expression.drop(1).trim()
        }
        return expression.takeIf { it.isNotEmpty() && it.any(Char::isDigit) }
    }

    private const val OPENERS = "\"'“‘:،,;[{"

    private fun lastSolid(text: String, end: Int): Char? =
        (end - 1 downTo 0).firstOrNull { text[it] != ' ' }?.let { text[it] }

    private fun nextSolid(text: String, start: Int): Char? =
        (start until text.length).firstOrNull { text[it] != ' ' }?.let { text[it] }

    private fun endsValue(c: Char?) = c != null && (c.isDigit() || c in ")%٪")

    private fun startsValue(c: Char?) = c != null && (c.isDigit() || c in "(.")

    private fun isTimesSign(text: String, index: Int): Boolean =
        endsValue(lastSolid(text, index)) && startsValue(nextSolid(text, index + 1))

    private fun normalize(raw: String): String = buildString {
        for (c in raw) {
            when {
                c == ' ' -> {}
                c.isDigit() -> append(Character.digit(c, 10))
                c == '×' || c == 'x' || c == 'X' -> append('*')
                c == '÷' -> append('/')
                c == '−' || c == '–' -> append('-')
                c == '٪' -> append('%')
                else -> append(c)
            }
        }
    }

    private fun format(value: BigDecimal): String? {
        if (value.signum() == 0) return "0"
        val rounded = value.setScale(MAX_DECIMALS, RoundingMode.HALF_UP).stripTrailingZeros()
        if (rounded.signum() == 0) return null // too small to show honestly
        if (rounded.precision() - rounded.scale() > MAX_WHOLE_DIGITS) return null
        return rounded.toPlainString()
    }

    /** Recursive descent over a [normalize]d expression. Anything unexpected ends in null. */
    private class Parser(private val text: String) {
        private var pos = 0
        private var operators = 0
        private var depth = 0

        private class NotASum : Exception()

        /** [percent] is set while the value is a bare percentage, e.g. the 10% in 200+10%. */
        private class Term(val value: BigDecimal, val percent: Boolean)

        fun parse(): BigDecimal? = try {
            val value = sum()
            if (pos != text.length || operators == 0) null else value
        } catch (_: NotASum) {
            null
        }

        private fun peek(): Char? = text.getOrNull(pos)

        private fun sum(): BigDecimal {
            if (++depth > MAX_DEPTH) throw NotASum()
            var total = product().value
            while (peek() == '+' || peek() == '-') {
                val minus = text[pos++] == '-'
                operators++
                val term = product()
                val amount = if (term.percent) total.multiply(term.value, PRECISION) else term.value
                total = if (minus) total.subtract(amount, PRECISION) else total.add(amount, PRECISION)
            }
            depth--
            return total
        }

        private fun product(): Term {
            var term = factor()
            while (true) {
                val op = peek()
                if (op != '*' && op != '/' && op != '(') return term
                if (op != '(') pos++ // "2(3+4)" multiplies too
                operators++
                val right = factor().value
                val value = if (op == '/') {
                    if (right.signum() == 0) throw NotASum()
                    term.value.divide(right, PRECISION)
                } else {
                    term.value.multiply(right, PRECISION)
                }
                term = Term(value, percent = false)
            }
        }

        private fun factor(): Term {
            var negative = false
            if (peek() == '-' || peek() == '+') {
                negative = text[pos++] == '-'
            }
            var value = if (peek() == '(') {
                pos++
                sum().also { if (peek() != ')') throw NotASum() else pos++ }
            } else {
                number()
            }
            val percent = peek() == '%'
            if (percent) {
                pos++
                operators++
                value = value.movePointLeft(2)
            }
            if (percent && peek()?.let { it.isDigit() || it == '.' || it == '%' } == true) throw NotASum()
            return Term(if (negative) value.negate() else value, percent)
        }

        private fun number(): BigDecimal {
            val start = pos
            while (peek()?.let { it.isDigit() || it == '.' || it == ',' } == true) pos++
            val raw = text.substring(start, pos)
            if (raw.length > MAX_NUMBER_LENGTH
                || !(PLAIN.matches(raw) || THOUSANDS.matches(raw) || LAKHS.matches(raw))) throw NotASum()
            // 0300-1234567 is a phone number, 007 a code.
            if (raw.length > 1 && raw[0] == '0' && raw[1] != '.') throw NotASum()
            return BigDecimal(raw.replace(",", "").removeSuffix("."))
        }
    }
}
