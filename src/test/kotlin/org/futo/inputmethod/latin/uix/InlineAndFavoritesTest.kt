package org.futo.inputmethod.latin.uix

import org.futo.inputmethod.latin.uix.actions.emoji.EmojiPanelTab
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
    fun favoriteGlyphsSerializeToggleAndReorderCleanly() {
        // Favorites now live inline above Recents inside the Emoji tab instead of a separate tab.
        assertEquals(
            listOf(EmojiPanelTab.Emoji, EmojiPanelTab.Kaomoji, EmojiPanelTab.Symbols),
            EmojiPanelTab.entries
        )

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

        // Reorder forward, backward, bounds, and persistence order
        val movedForward = moveFavoriteGlyphInList(initial, 0, 2)
        assertEquals(listOf(initial[1], initial[2], initial[0], initial[3]), movedForward)
        assertEquals(movedForward, parseFavoriteGlyphs(serializeFavoriteGlyphs(movedForward)))

        val movedBackward = moveFavoriteGlyphInList(movedForward, 3, 1)
        assertEquals(listOf(initial[1], initial[3], initial[2], initial[0]), movedBackward)

        // Out-of-bounds and no-op moves return unchanged list
        assertEquals(initial, moveFavoriteGlyphInList(initial, -1, 2))
        assertEquals(initial, moveFavoriteGlyphInList(initial, 0, 99))
        assertEquals(initial, moveFavoriteGlyphInList(initial, 1, 1))
    }
}
