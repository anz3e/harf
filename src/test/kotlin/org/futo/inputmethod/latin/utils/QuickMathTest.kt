package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickMathTest {
    private fun check(expected: String?, vararg texts: String) = texts.forEach {
        assertEquals(it, expected, QuickMath.resultFor(it))
    }

    @Test
    fun basicSums() {
        check("4", "2+2=", "2 + 2 =", "2 + 2 = ", "hello 2+2=", "line\n2+2=")
        check("6", "2×3=", "2*3=", "2x3=", "2 X 3=", "2(3)=")
        check("2.5", "5÷2=", "5/2=")
        check("-3", "5-8=", "5−8=", "5–8=")
        check("14", "2+3*4=")
        check("20", "(2+3)*4=", "(2+3) *4=")
        check("-6", "2*-3=", "2*(-3)=", "-2*3=")
    }

    @Test
    fun decimalsAndThousands() {
        check("0.3", "0.1+0.2=", ".1+.2=")
        check("1002", "1,000+2=")
        check("3.33333333", "10/3=")
        check("1", "1/3*3=")
        check(null, "1,5+2=")
    }

    @Test
    fun lakhsAndCurrency() {
        check("175000", "1,50,000+25,000=")
        check("700", "Rs500+200=", "Rs 500+200=", "Rs.500+200=", "\$500+200=", "Total PKR 500 + PKR 200=")
        check(null, "cars500+200=", "1,50,00+1=")
    }

    @Test
    fun longSumsAreReadWholeOrNotAtAll() {
        check("10000", List(40) { "250" }.joinToString("+") + "=")
        val tooLong = List(200) { "250" }.joinToString("+") + "="
        assertNull(QuickMath.resultFor(tooLong.takeLast(QuickMath.LOOKBACK)))
    }

    @Test
    fun percentages() {
        check("220", "200+10%=")
        check("180", "200-10%=")
        check("20", "200*10%=", "10%*200=")
        check("0.5", "50%=")
        check(null, "10%3=")
    }

    @Test
    fun startsWhereTheSumStarts() {
        check("10", "in 2026 5+5=", "Total: 5+5=", "Total - 7+3=", "a, 5+5=", "2+3=5+5=")
    }

    @Test
    fun nothingForOtherText() {
        check(null, "", "=", "5=", "hello=", "2+2", "2+2==", "a+1=", "x=", "+=", "2+=", "(2+3=", "2+3)=", "2..3+1=")
        check(null, "https://a.com/1/2=", "https://a.com/?q=", "abc123+1=")
        check(null, "0300-1234567=", "+923001234567=", "300-123-4567=", "26/12/2026=", "2026-12-26=")
    }

    @Test
    fun impossibleAndHuge() {
        check(null, "5/0=", "5/(3-3)=", "5÷0+1=")
        check("999999999999999998", "999999999999999999-1=")
        check(null, "999999999999*999999999999=", "9".repeat(40) + "+1=", "1/999999999999=")
        check(null, "(".repeat(50) + "1+1" + ")".repeat(50) + "=")
    }

    @Test
    fun keepsUrduDigits() {
        check("۴", "۲+۲=")
        assertNull(QuickMath.resultFor("۲="))
    }
}
