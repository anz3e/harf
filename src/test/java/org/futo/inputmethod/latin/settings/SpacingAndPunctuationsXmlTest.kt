package org.futo.inputmethod.latin.settings

import org.futo.inputmethod.latin.PunctuationSuggestions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class SpacingAndPunctuationsXmlTest {

    private fun parseXmlFile(file: File): ParsedData {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val root = doc.documentElement
        val strings = mutableMapOf<String, String>()
        val ints = mutableMapOf<String, Int>()
        val bools = mutableMapOf<String, Boolean>()
        val children = root.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            val name = node.getAttribute("name")
            when (node.tagName) {
                "string" -> strings[name] = node.textContent ?: ""
                "integer" -> ints[name] = node.textContent?.trim()?.toIntOrNull() ?: 0
                "bool" -> bools[name] = node.textContent?.trim()?.toBoolean() ?: false
            }
        }
        return ParsedData(strings, ints, bools)
    }

    private fun loadForLocale(locale: Locale): SpacingAndPunctuations {
        val dir = File("java/assets/spacing-and-punctuations")
        val config = ParsedData.buildCandidateList(locale, isSw600dp = false)
            .map { File(dir, "$it.xml") }
            .filter { it.exists() }
            .map { parseXmlFile(it) }
            .reduce { a, b -> a + b }
        val sentenceSep = config.ints["sentence_separator"]!!
        val abbrevMarker = config.ints["abbreviation_marker"]!!
        return SpacingAndPunctuations(
            sortedWordSeparators = config.strings["symbols_word_separators"].toSortedCodePointArray(),
            suggestPuncList = PunctuationSuggestions.newPunctuationSuggestions(emptyArray()),
            sentenceSeparatorAndSpace = String(intArrayOf(sentenceSep, ' '.code), 0, 2),
            currentLanguageHasSpaces = config.bools["current_language_has_spaces"]!!,
            usesAmericanTypography = locale.language == Locale.ENGLISH.language,
            usesGermanRules = locale.language == Locale.GERMAN.language,
            sortedSymbolsPrecededBySpace = config.strings["symbols_preceded_by_space"].toSortedCodePointArray(),
            sortedSymbolsOptionallyPrecededBySpace = config.strings["symbols_optionally_preceded_by_space"].toSortedCodePointArray(),
            sortedSymbolsFollowedBySpace = config.strings["symbols_followed_by_space"].toSortedCodePointArray(),
            sortedSymbolsFollowedBySpaceIffPrecededBySpace = config.strings["symbols_followed_by_space_iff_preceded_by_space"].toSortedCodePointArray(),
            sortedSymbolsClusteringTogether = config.strings["symbols_clustering_together"].toSortedCodePointArray(),
            sortedWordConnectors = config.strings["symbols_word_connectors"].toSortedCodePointArray(),
            sortedSentenceTerminators = config.strings["symbols_sentence_terminators"].toSortedCodePointArray(),
            sentenceSeparator = sentenceSep,
            abbreviationMarker = abbrevMarker
        )
    }

    @Test
    fun englishColonSemicolonAndClosingSymbolsAutoSpaceLikePeriod() {
        val sp = loadForLocale(Locale.US)

        for (ch in listOf('.', ',', ':', ';', '!', '?', ')', ']', '}', '…', '”', '»', '›')) {
            assertTrue("Expected '$ch' to be followed by space", sp.isUsuallyFollowedBySpace(ch.code))
            assertTrue("Expected '$ch' to be word separator", sp.isWordSeparator(ch.code))
            assertFalse("Expected '$ch' not to block space-swap", sp.isOptionallyPrecededBySpace(ch.code))
        }

        for (ch in listOf('-', '&', '—', '–')) {
            assertTrue(
                "Expected '$ch' to auto-space iff preceded by space",
                sp.isUsuallyFollowedBySpaceIffPrecededBySpace(ch.code)
            )
        }

        for (ch in listOf('/', '@', '#', '(', '[', '{', '\'')) {
            assertFalse("Did not expect '$ch' to be followed by space", sp.isUsuallyFollowedBySpace(ch.code))
        }
    }

    @Test
    fun urduPunctuationAutoSpacesAndTerminatesSentences() {
        val sp = loadForLocale(Locale("ur"))

        for (ch in listOf('۔', '،', '؟', '؛', ':', ';', '.', '!')) {
            assertTrue("Expected Urdu '$ch' to be followed by space", sp.isUsuallyFollowedBySpace(ch.code))
            assertTrue("Expected Urdu '$ch' to be word separator", sp.isWordSeparator(ch.code))
            assertFalse("Expected Urdu '$ch' not to block space-swap", sp.isOptionallyPrecededBySpace(ch.code))
        }

        assertTrue(sp.isSentenceSeparator('۔'.code))
        assertEquals("۔ ", sp.sentenceSeparatorAndSpace)
        assertTrue(sp.isSentenceTerminator('۔'.code))
        assertTrue(sp.isSentenceTerminator('؟'.code))
    }

    @Test
    fun romanUrduDoesNotInheritUrduScriptXml() {
        val urLatn = Locale.forLanguageTag("ur-Latn")
        val candidates = ParsedData.buildCandidateList(urLatn, isSw600dp = false)
        assertEquals(listOf("ur_Latn", "default"), candidates)
        assertFalse("ur_Latn must never fall back to bare ur.xml", candidates.contains("ur"))

        val sp = loadForLocale(urLatn)
        assertTrue(sp.isSentenceSeparator('.'.code))
        assertFalse(sp.isSentenceSeparator('۔'.code))
        assertEquals(". ", sp.sentenceSeparatorAndSpace)
    }

    @Test
    fun frenchPrecedingSpaceRulesRemainIntact() {
        val sp = loadForLocale(Locale.FRANCE)
        for (ch in listOf(';', ':', '!', '?')) {
            assertTrue(sp.isUsuallyPrecededBySpace(ch.code))
            assertTrue(sp.isUsuallyFollowedBySpace(ch.code))
        }
    }
}
