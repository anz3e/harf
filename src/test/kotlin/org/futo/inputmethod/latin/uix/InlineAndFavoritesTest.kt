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

        // Toggle removes existing item (even if toggled from a different tab type, e.g. AsciiEmoji vs Kaomoji)
        val afterRemove = toggleFavoriteGlyphInList(initial, FavoriteGlyph(FavoriteGlyphType.AsciiEmoji, "¯\\_(ツ)_/¯"))
        assertEquals(FavoriteToggleStatus.Removed, afterRemove.status)
        assertEquals(listOf(initial[0], initial[2], initial[3]), afterRemove.items)

        // Toggle appends new item
        val newItem = FavoriteGlyph(FavoriteGlyphType.Emoji, "🔥")
        val afterAdd = toggleFavoriteGlyphInList(afterRemove.items, newItem)
        assertEquals(FavoriteToggleStatus.Added, afterAdd.status)
        assertEquals(afterRemove.items + newItem, afterAdd.items)

        // Cap reports Full without dropping silently or reporting Added
        val fullList = (1..FavoriteGlyphLimit).map { FavoriteGlyph(FavoriteGlyphType.Symbol, "s$it") }
        val overCap = toggleFavoriteGlyphInList(fullList, FavoriteGlyph(FavoriteGlyphType.Emoji, "✨"))
        assertEquals(FavoriteToggleStatus.Full, overCap.status)
        assertEquals(FavoriteGlyphLimit, overCap.items.size)

        // Search matches kaomoji/symbol catalogs AND extra emoji keywords
        val arrowMatches = filterFavoriteGlyphs(initial, isSearching = true, query = "arrow")
        assertEquals(listOf(FavoriteGlyph(FavoriteGlyphType.Symbol, "→")), arrowMatches)
        val shrugMatches = filterFavoriteGlyphs(initial, isSearching = true, query = "shrug")
        assertEquals(listOf(FavoriteGlyph(FavoriteGlyphType.Kaomoji, "¯\\_(ツ)_/¯")), shrugMatches)
        val emojiMatches = filterFavoriteGlyphs(
            initial,
            isSearching = true,
            query = "joy",
            extraKeywords = { fav -> if (fav.value == "😂") listOf("face with tears of joy", "laugh") else emptyList() },
        )
        assertEquals(listOf(FavoriteGlyph(FavoriteGlyphType.Emoji, "😂")), emojiMatches)
    }
}
