package org.futo.inputmethod.v2keyboard

import org.futo.inputmethod.latin.utils.HarfLayoutStyle
import org.futo.inputmethod.latin.utils.HarfNumberKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Reads the shipped Harf layouts with the app's own parser. */
class HarfLayoutsTest {
    private val folder = listOf("java/assets/layouts", "../java/assets/layouts").map { File(it) }.first { it.isDirectory }
    private val files = File(folder, "Harf").listFiles { f -> f.extension == "yaml" }!!.associateBy { it.nameWithoutExtension }

    private fun load(name: String): Keyboard = parseKeyboardYamlString(files.getValue(name).readText())

    private fun Key.asBase(): BaseKey? = when(this) {
        is BaseKey -> this
        is FlickKey -> primary.asBase()
        is CaseSelector -> normal.asBase()
        else -> null
    }

    private fun label(key: Key): String = when(key) {
        is EnterKey -> "enter"
        is ActionKey -> "emoji"
        is ShiftKey -> "shift"
        is DeleteKey -> "delete"
        is SpaceKey -> "space"
        else -> key.asBase()!!.spec.let {
            when {
                it.contains("key_space") -> "space"
                it.contains("key_delete") -> "delete"
                it.contains("keylabel_to_alpha") -> "ABC"
                it == "|" -> it
                else -> it.substringBefore("|")
            }
        }
    }

    private fun List<Row>.labels() = filter { !it.isNumberRow }.map { row -> row.keys.joinToString(" ") { label(it) } }
    private fun Keyboard.labels() = getEffectiveRows(0).labels()

    @Test
    fun everyLayoutLoadsAndEveryPageItNeedsExists() {
        assertTrue(files.size >= 20)
        for(name in files.keys) {
            val overrides = load(name).apply { getEffectiveRows(0); getEffectiveRows(1) }.layoutSetOverrides
            for(page in listOf(overrides.number, overrides.symbols, overrides.symbolsShifted)) {
                if(page.startsWith("harf_")) load(page)
            }
        }
        val mapping = File(folder, "mapping.yaml").readText()
        for(layout in HarfLayoutStyle.entries.flatMap { it.layouts }) {
            load(layout)
            assertTrue(layout, mapping.contains("- $layout\n"))
        }
    }

    @Test
    fun digitsOfferTheAgreedChoices() {
        val qwerty = load("harf_qwerty").getEffectiveRows(0).first { it.isLetterRow }.keys.map { it.asBase()!! }
        "1234567890".forEachIndexed { i, digit ->
            val expected = listOf(digit.toString()) + HarfNumberKeys.extras.getValue(digit.toString())
            assertEquals(expected, qwerty[i].moreKeys.take(expected.size))
        }

        val pages = listOf("harf_123", "harf_samsung_123", "harf_gboard_123", "harf_gboard_symbols").flatMap { listOf(it, it + "_ur") }
        for(page in pages) {
            val digits = load(page).getEffectiveRows(0).filter { !it.isNumberRow }.flatMap { it.keys }
                .mapNotNull { it.asBase() }.filter { it.spec in HarfNumberKeys.extras }
            assertEquals(page, 10, digits.size)
            for(key in digits) {
                assertEquals("$page ${key.spec}", HarfNumberKeys.extras[key.spec], key.moreKeys)
                assertTrue("$page ${key.spec}", key.baseFirstInMoreKeys)
            }
        }
    }

    @Test
    fun numberRowFollowsTheSettingOnEveryLetterLayout() {
        for(layout in HarfLayoutStyle.entries.flatMap { it.layouts }) {
            assertEquals(layout, NumberRowMode.UserConfigurable, load(layout).numberRowMode)
            assertTrue(layout, load(layout).harfNumbers)
        }
    }

    @Test
    fun bottomRowOfHarfFollowsTheAdaptiveReference() {
        assertEquals("123 emoji , space . enter", load("harf_qwerty").labels().last())
        val period = load("harf_qwerty").getEffectiveRows(0).last().keys.filterIsInstance<FlickKey>().single()
        assertEquals("!", label(period.left!!))
        assertEquals("?", label(period.right!!))
        assertTrue(period.primary.asBase()!!.moreKeys.isNotEmpty())
    }

    @Test
    fun samsungStyleMatchesTheScreenshots() {
        assertEquals(
            listOf("q w e r t y u i o p", "a s d f g h j k l", "shift z x c v b n m delete", "!#1 emoji space . enter"),
            load("harf_samsung_qwerty").labels()
        )
        val hints = load("harf_samsung_qwerty").getEffectiveRows(0).filter { it.isLetterRow }
            .map { row -> row.keys.mapNotNull { it.asBase()?.moreKeys?.firstOrNull()?.substringBefore("|") }.joinToString("") }
        assertEquals(listOf("1234567890", "!@#%^&*()", "-'\":;,?"), hints)

        assertEquals(
            listOf("1 2 3 delete", "4 5 6 enter", "7 8 9 .,-/", "!@# ABC 0 space emoji"),
            load("harf_samsung_123").labels()
        )

        val symbols = load("harf_samsung_symbols")
        assertEquals(
            listOf("! ? . , ( ) delete", "@ : ; / - ♡ enter", "* _ % ~ ^ # .,?!", "123 ABC 1/3 space emoji"),
            symbols.labels()
        )
        assertEquals(
            listOf(
                listOf("+ × ÷ = \" ' delete", "& ♤ ☆ ♧ \\ ₩ enter", "< > { } [ ] .,?!", "123 ABC 2/3 space emoji"),
                listOf("` | $ € £ ¥ delete", "° ○ ● □ ■ ◇ enter", "※ 《 》 ¤ ¡ ¿ .,?!", "123 ABC 3/3 space emoji")
            ),
            symbols.altPages.map { it.labels() }
        )
    }

    @Test
    fun urduLettersAreTheSameInEveryStyle() {
        fun letters(name: String) = load(name).getEffectiveRows(0).filter { it.isLetterRow }.map { it.keys }

        val harf = letters("harf_urdu")
        assertEquals(4, harf.size)
        assertEquals(harf, letters("harf_gboard_urdu"))
        assertEquals(harf, letters("harf_samsung_urdu"))
    }
}
