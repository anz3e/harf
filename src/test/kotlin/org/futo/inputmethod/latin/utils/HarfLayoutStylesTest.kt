package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HarfLayoutStylesTest {
    private val english = listOf("harf_qwerty", "harf_gboard_qwerty", "harf_samsung_qwerty", "qwerty")
    private val offered: (String) -> List<String> = { if(it.startsWith("en")) english else listOf("azerty") }

    private fun apply(style: HarfLayoutStyle, active: String, vararg subtypes: String) =
        HarfLayoutStyles.apply(linkedSetOf(*subtypes), active, style, offered)

    @Test
    fun switchesEnglishRomanUrduAndUrduTogether() {
        val en = "en_US:KeyboardLayoutSet=harf_qwerty:"
        val roman = "ur__#Latn:KeyboardLayoutSet=harf_qwerty:"
        val urdu = "ur:KeyboardLayoutSet=harf_urdu:"
        val fr = "fr:KeyboardLayoutSet=azerty:"

        val result = apply(HarfLayoutStyle.Samsung, urdu, en, roman, urdu, fr)
        assertEquals(
            listOf(
                "en_US:KeyboardLayoutSet=harf_samsung_qwerty:",
                "ur__#Latn:KeyboardLayoutSet=harf_samsung_qwerty:",
                "ur:KeyboardLayoutSet=harf_samsung_urdu:",
                fr
            ),
            result.subtypes.toList()
        )
        assertEquals("ur:KeyboardLayoutSet=harf_samsung_urdu:", result.active)

        val back = HarfLayoutStyles.apply(result.subtypes, result.active, HarfLayoutStyle.Harf, offered)
        assertEquals(StyledSubtypes(linkedSetOf(en, roman, urdu, fr), urdu), back)
    }

    @Test
    fun keepsOtherExtraValues() {
        val result = apply(
            HarfLayoutStyle.Gboard,
            "en_US:A=1,KeyboardLayoutSet=harf_qwerty,B=2:en-US",
            "en_US:A=1,KeyboardLayoutSet=harf_qwerty,B=2:en-US"
        )
        assertEquals("en_US:A=1,KeyboardLayoutSet=harf_gboard_qwerty,B=2:en-US", result.active)
    }

    @Test
    fun stockQwertyIsOnlyReplacedWhenNothingElseCanBe() {
        val stock = "en_US:KeyboardLayoutSet=qwerty:"
        val harf = "en_GB:KeyboardLayoutSet=harf_qwerty:"

        assertEquals(
            linkedSetOf(stock, "en_GB:KeyboardLayoutSet=harf_gboard_qwerty:"),
            apply(HarfLayoutStyle.Gboard, stock, stock, harf).subtypes
        )
        assertEquals(
            "en_US:KeyboardLayoutSet=harf_gboard_qwerty:",
            apply(HarfLayoutStyle.Gboard, stock, stock).active
        )

        // Not offered for this language, and custom layouts are never touched
        val portuguese = "pt:KeyboardLayoutSet=qwerty:"
        val custom = "en_US:KeyboardLayoutSet=custom0:"
        assertEquals(linkedSetOf(portuguese, custom), apply(HarfLayoutStyle.Samsung, custom, portuguese, custom).subtypes)
    }

    @Test
    fun readsTheStyleInUse() {
        assertEquals(HarfLayoutStyle.Harf, HarfLayoutStyles.styleOf("en_US:KeyboardLayoutSet=harf_qwerty:"))
        assertEquals(HarfLayoutStyle.Harf, HarfLayoutStyles.styleOf("ur:KeyboardLayoutSet=swiftkey_urdu:"))
        assertEquals(HarfLayoutStyle.Gboard, HarfLayoutStyles.styleOf("ur:KeyboardLayoutSet=harf_gboard_urdu:"))
        assertNull(HarfLayoutStyles.styleOf("en_US:"))
        assertNull(HarfLayoutStyles.styleOf(""))
    }

    @Test
    fun newLanguagesStartWithTheChosenStyle() {
        assertEquals("harf_samsung_qwerty", HarfLayoutStyles.preferStyle(english, HarfLayoutStyle.Samsung).first())
        assertEquals(english.toSet(), HarfLayoutStyles.preferStyle(english, HarfLayoutStyle.Samsung).toSet())
        assertEquals(english, HarfLayoutStyles.preferStyle(english, HarfLayoutStyle.Harf))
        assertEquals(listOf("azerty"), HarfLayoutStyles.preferStyle(listOf("azerty"), HarfLayoutStyle.Gboard))
        assertEquals(emptyList<String>(), HarfLayoutStyles.preferStyle(emptyList(), HarfLayoutStyle.Gboard))
    }
}
