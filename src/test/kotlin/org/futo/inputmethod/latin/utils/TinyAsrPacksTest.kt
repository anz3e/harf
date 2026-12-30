package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TinyAsrPacksTest {
    private fun pack(language: String, script: String = "", country: String = "") =
        TinyAsrPacks.choose(language, script, country)?.let { it.pack.id to it.code }

    @Test
    fun urduAndEnglishAreBuiltIn() {
        assertEquals("hi-mr-ur" to "ur", pack("ur"))
        assertEquals("hi-mr-ur" to "ur", pack("ur", "Latn", "PK"))
        assertEquals("en-ru-uk" to "en", pack("en", country = "GB"))
        assertTrue(TinyAsrPacks.choose("ur")!!.pack.builtIn)
        assertTrue(TinyAsrPacks.choose("en")!!.pack.builtIn)
    }

    @Test
    fun aRelatedLanguageUsesThePackAlreadyThere() {
        assertEquals(TinyAsrPacks.choose("ur")!!.pack, TinyAsrPacks.choose("hi")!!.pack)
    }

    @Test
    fun androidLocalesBecomeModelCodes() {
        assertEquals("he" to "he", pack("iw"))
        assertEquals("id-ms" to "id", pack("in"))
        assertEquals("zh" to "zh-Hant", pack("zh", country = "TW"))
        assertEquals("zh" to "zh-Hans", pack("zh", country = "CN"))
        assertEquals("bg-sr-hr-bs-sl-mk" to "sr_latn", pack("sr", "Latn"))
        assertEquals("nl-sv-no-da-is-af" to "no-Bokmål", pack("nb"))
        assertNull(pack("eo"))
    }

    @Test
    fun eachCodeIsInOnePackOnly() {
        val codes = TinyAsrPacks.all.flatMap { it.codes }
        assertEquals(codes.size, codes.distinct().size)
    }
}
