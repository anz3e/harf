package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenCommandsTest {
    private fun said(text: String) = SpokenCommands.apply(text)

    @Test
    fun englishCommandsBecomeMarks() {
        assertEquals("Hello, how are you?", said("Hello comma how are you question mark"))
        assertEquals("Hello, how are you", said("Hello, comma, how are you"))
        assertEquals("Done.\nNext one", said("Done full stop new line next one"))
        assertEquals("Thanks.\nBye.", said("Thanks. New line. Bye."))
        assertEquals("One\n\nTwo!", said("one new paragraph two exclamation mark").replaceFirst("one", "One"))
        assertEquals("\n", said("New line."))
        assertEquals(",", said("comma"))
    }

    @Test
    fun urduCommandsBecomeUrduMarks() {
        assertEquals("سلام\u060C کیا حال ہے\u061F", said("سلام کوما کیا حال ہے سوالیہ نشان"))
        assertEquals("ٹھیک ہے\u06D4\nکل ملتے ہیں", said("ٹھیک ہے فل سٹاپ نئی لائن کل ملتے ہیں"))
    }

    @Test
    fun wordsThatOnlyContainACommandStay() {
        for (text in listOf("commas and newlines", "a full stopper", "دہشت گردی کا خاتمہ",
                "just talking, nothing to do.")) {
            assertEquals(text, said(text))
        }
    }
}
