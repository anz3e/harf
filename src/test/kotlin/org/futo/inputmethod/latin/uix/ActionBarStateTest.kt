package org.futo.inputmethod.latin.uix

import org.futo.inputmethod.latin.SuggestedWords.SuggestedWordInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionBarStateTest {

    private fun wordInfo(word: String, kind: Int = SuggestedWordInfo.KIND_CORRECTION): SuggestedWordInfo =
        SuggestedWordInfo(word, "", 100, kind, null, 0, 0)

    @Test
    fun commonPrefixLengthHandlesSharedPrefixesAndEmojiSurrogates() {
        assertEquals(3, commonPrefixLength("now", "now can"))
        assertEquals(1, commonPrefixLength("sounds", "smooth"))
        assertEquals(2, commonPrefixLength("small", "smoothly"))
        assertEquals(0, commonPrefixLength("hello", "Hello"))
        assertEquals(0, commonPrefixLength("", "nowhere"))
        // Two different astral emojis share high surrogate \uD83D; must not split it.
        assertEquals(0, commonPrefixLength("😀", "😂"))
        assertEquals(2, commonPrefixLength("😊", "😊"))
    }

    @Test
    fun staggeredCharAlphaKeepsSharedPrefixSolidAndWavesTails() {
        // Shared prefix [0..2) ("sm") stays solid on incoming and hidden on outgoing.
        assertEquals(1f, staggeredCharAlpha(0, startIndex = 2, totalCount = 6, progress = 0.5f, incoming = true), 1e-4f)
        assertEquals(0f, staggeredCharAlpha(0, startIndex = 2, totalCount = 6, progress = 0.5f, incoming = false), 1e-4f)

        // At progress = 0, outgoing tail is fully opaque and incoming tail is fully hidden (zero blink).
        assertEquals(1f, staggeredCharAlpha(2, startIndex = 2, totalCount = 6, progress = 0f, incoming = false), 1e-4f)
        assertEquals(0f, staggeredCharAlpha(2, startIndex = 2, totalCount = 6, progress = 0f, incoming = true), 1e-4f)

        // At progress = 1, outgoing tail is hidden and incoming tail is fully opaque.
        assertEquals(0f, staggeredCharAlpha(5, startIndex = 2, totalCount = 6, progress = 1f, incoming = false), 1e-4f)
        assertEquals(1f, staggeredCharAlpha(5, startIndex = 2, totalCount = 6, progress = 1f, incoming = true), 1e-4f)

        // Mid-wave: incoming fades left-to-right (earlier index brighter than later index).
        val inFirst = staggeredCharAlpha(2, startIndex = 2, totalCount = 6, progress = 0.4f, incoming = true)
        val inLast = staggeredCharAlpha(5, startIndex = 2, totalCount = 6, progress = 0.4f, incoming = true)
        assertTrue("Incoming wave should reveal left-to-right", inFirst > inLast)

        // Mid-wave: outgoing fades right-to-left (later index fades out before earlier index).
        val outFirst = staggeredCharAlpha(2, startIndex = 2, totalCount = 6, progress = 0.4f, incoming = false)
        val outLast = staggeredCharAlpha(5, startIndex = 2, totalCount = 6, progress = 0.4f, incoming = false)
        assertTrue("Outgoing wave should dissolve right-to-left", outFirst > outLast)
    }

    @Test
    fun resolveSuggestionSlotsKeepsStableRolesWithoutMusicalChairs() {
        val typed = wordInfo("ther", SuggestedWordInfo.KIND_TYPED)
        val there = wordInfo("there")
        val their = wordInfo("their")
        val theres = wordInfo("there's")
        val smile = wordInfo("😊", SuggestedWordInfo.KIND_EMOJI_SUGGESTION)

        // Mid-word with autocorrect: Left = verbatim, Center = primary, Right = runner-up.
        val autoLayout = SuggestionLayout(
            autocorrectMatch = there,
            sortedMatches = listOf(their, theres),
            emojiMatches = emptyList(),
            verbatimWord = typed,
            areSuggestionsClueless = false,
            isGestureBatch = false,
            swipePrimaryElement = null,
            presentableSuggestions = listOf(typed, there, their, theres)
        )
        val autoSlots = resolveSuggestionSlots(autoLayout)
        assertFalse(autoSlots.isSingleSlot)
        assertEquals("ther", autoSlots.left?.mWord)
        assertEquals("there", autoSlots.center?.mWord)
        assertEquals("their", autoSlots.right?.mWord)

        // Exact typed match (autocorrect off): no duplicate verbatim; Center stays "there", Right stays "their".
        val exactTyped = wordInfo("there", SuggestedWordInfo.KIND_TYPED)
        val exactLayout = SuggestionLayout(
            autocorrectMatch = null,
            sortedMatches = listOf(there, theres, their),
            emojiMatches = emptyList(),
            verbatimWord = exactTyped,
            areSuggestionsClueless = false,
            isGestureBatch = false,
            swipePrimaryElement = null,
            presentableSuggestions = listOf(exactTyped, there, theres, their)
        )
        val exactSlots = resolveSuggestionSlots(exactLayout)
        assertFalse(exactSlots.isSingleSlot)
        assertEquals("there's", exactSlots.left?.mWord)
        assertEquals("there", exactSlots.center?.mWord)
        assertEquals("their", exactSlots.right?.mWord)

        // Emoji always anchors in the Right slot (like Samsung).
        val emojiSlots = resolveSuggestionSlots(exactLayout.copy(emojiMatches = listOf(smile)))
        assertEquals("there's", emojiSlots.left?.mWord)
        assertEquals("there", emojiSlots.center?.mWord)
        assertEquals("😊", emojiSlots.right?.mWord)

        // Gesture batch uses single centered slot.
        val gestureSlots = resolveSuggestionSlots(
            SuggestionLayout(
                autocorrectMatch = null,
                sortedMatches = emptyList(),
                emojiMatches = emptyList(),
                verbatimWord = typed,
                areSuggestionsClueless = false,
                isGestureBatch = true,
                swipePrimaryElement = null,
                presentableSuggestions = listOf(typed)
            )
        )
        assertTrue(gestureSlots.isSingleSlot)
        assertNull(gestureSlots.left)
        assertEquals("ther", gestureSlots.center?.mWord)
        assertNull(gestureSlots.right)
    }

    @Test
    fun toolbarModeShowsOnEmptySelectionEnterAndSettledEmptySuggestions() {
        assertTrue(shouldShowToolsMode(editorHasText = false, hasTextSelection = false, isActionsExpanded = false, hasVisibleSuggestions = true, emptySuggestionsSettled = false))
        assertTrue(shouldShowToolsMode(editorHasText = true, hasTextSelection = true, isActionsExpanded = false, hasVisibleSuggestions = true, emptySuggestionsSettled = false))
        assertTrue(shouldShowToolsMode(editorHasText = true, hasTextSelection = false, isActionsExpanded = true, hasVisibleSuggestions = true, emptySuggestionsSettled = false))
        assertFalse(shouldShowToolsMode(editorHasText = true, hasTextSelection = false, isActionsExpanded = false, hasVisibleSuggestions = false, emptySuggestionsSettled = false))
        assertTrue(shouldShowToolsMode(editorHasText = true, hasTextSelection = false, isActionsExpanded = false, hasVisibleSuggestions = false, emptySuggestionsSettled = true))
        assertFalse(shouldShowToolsMode(editorHasText = true, hasTextSelection = false, isActionsExpanded = false, hasVisibleSuggestions = true, emptySuggestionsSettled = false))
    }
}
