package org.futo.inputmethod.latin.uix.actions

import org.futo.inputmethod.latin.uix.actions.emoji.KaomojiItems
import org.futo.inputmethod.latin.uix.actions.emoji.SymbolItems
import org.futo.inputmethod.latin.uix.actions.emoji.filterGlyphItems
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncognitoAndGlyphsTest {

    @After
    fun resetIncognito() {
        IncognitoMode.setEnabled(false)
    }

    @Test
    fun incognitoModeTogglesAndSyncsComposeState() {
        IncognitoMode.setEnabled(false)
        assertFalse(IncognitoMode.isEnabled())
        assertFalse(IncognitoMode.enabled.value)

        assertTrue(IncognitoMode.toggle())
        assertTrue(IncognitoMode.isEnabled())
        assertTrue(IncognitoMode.enabled.value)

        assertFalse(IncognitoMode.toggle())
        assertFalse(IncognitoMode.isEnabled())
        assertFalse(IncognitoMode.enabled.value)
    }

    @Test
    fun kaomojiAndSymbolCatalogsAreDistinctAndSearchable() {
        assertTrue(KaomojiItems.size >= 40)
        assertTrue(SymbolItems.size >= 80)
        assertEquals(KaomojiItems.size, KaomojiItems.map { it.value }.distinct().size)
        assertEquals(SymbolItems.size, SymbolItems.map { it.value }.distinct().size)

        val shrugs = filterGlyphItems(KaomojiItems, selectedCategory = "All", isSearching = true, query = "shrug")
        assertTrue(shrugs.any { it.value == "¯\\_(ツ)_/¯" })

        val rupees = filterGlyphItems(SymbolItems, selectedCategory = "All", isSearching = true, query = "rupee")
        assertTrue(rupees.any { it.value == "₨" })
        assertTrue(rupees.any { it.value == "₹" })

        val arrowsOnly = filterGlyphItems(SymbolItems, selectedCategory = "Arrows", isSearching = false, query = "")
        assertTrue(arrowsOnly.isNotEmpty())
        assertTrue(arrowsOnly.all { it.category == "Arrows" })
    }
}
