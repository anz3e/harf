package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class HarfNumberKeysTest {
    @Test
    fun choicesAreTheAgreedOnes() {
        val expected = mapOf(
            "1" to "¹½⅓¼⅛", "2" to "²⅔⅖", "3" to "³¾⅗⅜", "4" to "⁴⅘", "5" to "⁵⅚⅝",
            "6" to "⁶", "7" to "⁷⅞", "8" to "⁸", "9" to "⁹", "0" to "⁰°ⁿ"
        )
        assertEquals(expected, HarfNumberKeys.extras.mapValues { it.value.joinToString("") })
    }

    @Test
    fun noSubscripts() {
        assertFalse(HarfNumberKeys.extras.values.flatten().any { it.single() in '\u2080'..'\u209C' })
    }

    @Test
    fun numbersAreDroppedFromLettersAndNothingElse() {
        assertEquals(listOf("%|%", "%"), HarfNumberKeys.withoutNumbers(listOf("1", "¹", "½", "⅓", "¼", "⅛", "%|%", "%")))
        assertEquals(listOf("%"), HarfNumberKeys.withoutNumbers(listOf("6", "%")))
        assertEquals(listOf("@", "%"), HarfNumberKeys.withoutNumbers(listOf("@", "%")))
        assertEquals(emptyList<String>(), HarfNumberKeys.withoutNumbers(emptyList()))
    }

    @Test
    fun capsLabelsOnlyForPlainLetters() {
        assertEquals("A", HarfKeyLabels.capsLabel("a"))
        assertEquals("Z", HarfKeyLabels.capsLabel("z"))
        for(label in listOf("", "A", "é", "ß", "1", "ab", "ABC", "ا", "?123")) {
            assertNull(label, HarfKeyLabels.capsLabel(label))
        }
    }
}
