package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class UrduTransliterationTest {

    @Test
    fun commonOverrides() {
        assertEquals("kya hal hai", UrduTransliteration.toRoman("کیا حال ہے"))
        assertEquals("main karun ga", UrduTransliteration.toRoman("میں کروں گا"))
    }

    @Test
    fun normalizesLookAlikesAndStripsDiacritics() {
        // Look-alikes + harakat still hit COMMON overrides.
        assertEquals("main", UrduTransliteration.toRoman("مَيْں"))
        assertEquals("kya", UrduTransliteration.toRoman("كِيا"))
        assertEquals("kitaab", UrduTransliteration.toRoman("كِتَاب"))
        assertEquals("pani", UrduTransliteration.toRoman("پَانِي"))

        // Look-alikes + trailing harakat also work in fallback transliteration.
        assertEquals("kmra", UrduTransliteration.toRoman("کمرَہُ"))
        assertEquals("khoshi", UrduTransliteration.toRoman("خوشى"))
        assertEquals("khana", UrduTransliteration.toRoman("خانۀ"))
        assertEquals("mdrsa", UrduTransliteration.toRoman("مَدْرَسَة"))
        assertEquals("ghar", UrduTransliteration.toRoman("گھَر"))
        assertEquals("bhr", UrduTransliteration.toRoman("بھَر"))
        assertEquals("", UrduTransliteration.toRoman("\u064E\u0650\u0670"))
    }

    @Test
    fun mapsUrduPunctuationAndDigitsToAscii() {
        assertEquals("salam, aap kaise hain?", UrduTransliteration.toRoman("سلام، آپ کیسے ہیں؟"))
        assertEquals("haan; kal.", UrduTransliteration.toRoman("ہاں؛ کل۔"))
        assertEquals("0300", UrduTransliteration.toRoman("۰۳۰۰"))
        assertEquals("123", UrduTransliteration.toRoman("١٢٣"))
        assertEquals("OK.", UrduTransliteration.toRoman("OK۔"))
        assertEquals("Hello, world! 42", UrduTransliteration.toRoman("Hello, world! 42"))
    }
}
