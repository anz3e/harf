package org.futo.inputmethod.latin.uix

import org.futo.inputmethod.latin.uix.actions.emoji.EmojiPanelTab
import org.futo.inputmethod.latin.uix.actions.emoji.filterFavoriteGlyphs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineAndFavoritesTest {

    @Test
    fun inlineAutofillStaysVisibleOnNullOrNonTextEventsAndReshowsWhenCleared() {
        // Password/WebView returning null on a non-text event must not hide chips
        assertFalse(resolveInlineHiddenByTyping(currentlyHidden = false, textBlank = null, textChanged = false))
        assertTrue(resolveInlineHiddenByTyping(currentlyHidden = true, textBlank = null, textChanged = false))

        // Typing into a password field (null textBeforeCursor, textChanged = true) hides chips
        assertTrue(resolveInlineHiddenByTyping(currentlyHidden = false, textBlank = null, textChanged = true))

        // Backspacing until empty (textBlank = true) shows chips again
        assertFalse(resolveInlineHiddenByTyping(currentlyHidden = true, textBlank = true, textChanged = true))

        // Explicit non-blank (e.g. CJK preedit) hides chips
        assertTrue(resolveInlineHiddenByTyping(currentlyHidden = false, textBlank = false, textChanged = false))
    }

    @Test
    fun favoriteGlyphsSerializeToggleAndSearchCleanly() {
        assertEquals(EmojiPanelTab.Favorites, EmojiPanelTab.entries.first())

        val initial = listOf(
            FavoriteGlyph(FavoriteGlyphType.Emoji, "😂"),
            FavoriteGlyph(FavoriteGlyphType.Kaomoji, "¯\\_(ツ)_/¯"),
            FavoriteGlyph(FavoriteGlyphType.Symbol, "→"),
            FavoriteGlyph(FavoriteGlyphType.AsciiEmoji, "<|>:)"),
        )
        val raw = serializeFavoriteGlyphs(initial)
        assertEquals(initial, parseFavoriteGlyphs(raw))

        // Toggle removes existing item and preserves order of remaining items
        val (afterRemove, added1) = toggleFavoriteGlyphInList(initial, initial[1])
        assertFalse(added1)
        assertEquals(listOf(initial[0], initial[2], initial[3]), afterRemove)

        // Toggle appends new item
        val newItem = FavoriteGlyph(FavoriteGlyphType.Emoji, "🔥")
        val (afterAdd, added2) = toggleFavoriteGlyphInList(afterRemove, newItem)
        assertTrue(added2)
        assertEquals(afterRemove + newItem, afterAdd)

        // Search matches by kaomoji/symbol keywords as well as literal glyph
        val arrowMatches = filterFavoriteGlyphs(initial, isSearching = true, query = "arrow")
        assertEquals(listOf(FavoriteGlyph(FavoriteGlyphType.Symbol, "→")), arrowMatches)
        val shrugMatches = filterFavoriteGlyphs(initial, isSearching = true, query = "shrug")
        assertEquals(listOf(FavoriteGlyph(FavoriteGlyphType.Kaomoji, "¯\\_(ツ)_/¯")), shrugMatches)
    }
}
