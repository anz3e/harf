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
    fun typedPrefixLengthMatchesCenterPrefixesCaseInsensitively() {
        assertEquals(3, computeTypedPrefixLength("deep", "dee", isCenterSlot = true, isVerbatim = false, isEmoji = false))
        assertEquals(4, computeTypedPrefixLength("deep", "deep", isCenterSlot = true, isVerbatim = false, isEmoji = false))
        assertEquals(3, computeTypedPrefixLength("Deep", "dee", isCenterSlot = true, isVerbatim = false, isEmoji = false))
        assertEquals(0, computeTypedPrefixLength("the", "teh", isCenterSlot = true, isVerbatim = false, isEmoji = false))
        assertEquals(0, computeTypedPrefixLength("seek", "", isCenterSlot = true, isVerbatim = false, isEmoji = false))
        assertEquals(0, computeTypedPrefixLength("deep", "dee", isCenterSlot = false, isVerbatim = false, isEmoji = false))
        assertEquals(0, computeTypedPrefixLength("dee", "dee", isCenterSlot = true, isVerbatim = true, isEmoji = false))
        assertEquals(0, computeTypedPrefixLength("😀", "dee", isCenterSlot = true, isVerbatim = false, isEmoji = true))
    }

    @Test
    fun resolveSuggestionSlotsKeepsThreeStableSlotsAcrossTypingModes() {
        val typed = wordInfo("dee", SuggestedWordInfo.KIND_TYPED)
        val deep = wordInfo("deep")
        val deer = wordInfo("deer")
        val deed = wordInfo("deed")

        val autocorrectLayout = SuggestionLayout(
            autocorrectMatch = deep,
            sortedMatches = listOf(deer, deed),
            emojiMatches = emptyList(),
            verbatimWord = typed,
            areSuggestionsClueless = false,
            isGestureBatch = false,
            swipePrimaryElement = null,
            presentableSuggestions = listOf(typed, deep, deer, deed)
        )
        val autoSlots = resolveSuggestionSlots(autocorrectLayout)
        assertFalse(autoSlots.isSingleSlot)
        assertEquals("deer", autoSlots.left?.mWord)
        assertEquals("deep", autoSlots.center?.mWord)
        assertEquals("dee", autoSlots.right?.mWord)

        val nonAutoLayout = SuggestionLayout(
            autocorrectMatch = null,
            sortedMatches = listOf(deep, deer, deed),
            emojiMatches = emptyList(),
            verbatimWord = typed,
            areSuggestionsClueless = false,
            isGestureBatch = false,
            swipePrimaryElement = null,
            presentableSuggestions = listOf(typed, deep, deer, deed)
        )
        val normalSlots = resolveSuggestionSlots(nonAutoLayout)
        assertFalse(normalSlots.isSingleSlot)
        assertEquals("deer", normalSlots.left?.mWord)
        assertEquals("deep", normalSlots.center?.mWord)
        assertEquals("deed", normalSlots.right?.mWord)

        val singleWordLayout = SuggestionLayout(
            autocorrectMatch = null,
            sortedMatches = emptyList(),
            emojiMatches = emptyList(),
            verbatimWord = typed,
            areSuggestionsClueless = false,
            isGestureBatch = false,
            swipePrimaryElement = null,
            presentableSuggestions = listOf(typed)
        )
        val singleSlots = resolveSuggestionSlots(singleWordLayout)
        assertFalse(singleSlots.isSingleSlot)
        assertNull(singleSlots.left)
        assertEquals("dee", singleSlots.center?.mWord)
        assertNull(singleSlots.right)

        val gestureSlots = resolveSuggestionSlots(singleWordLayout.copy(isGestureBatch = true))
        assertTrue(gestureSlots.isSingleSlot)
        assertEquals("dee", gestureSlots.center?.mWord)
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

    @Test
    fun inkFillSpanHandlesPrefixDropMidAnimationWithoutCrashing() {
        // Regression for 0.28 crash: Space/new-word drops typedPrefixLength to 0 while
        // previous inkStart (2..3) is still animating (inkProgress < 1f).
        assertNull(computeInkFillSpan(wordLength = 3, typedPrefixLength = 0, inkStart = 2, inkEnd = 3, inkProgress = 0.4f))
        assertNull(computeInkFillSpan(wordLength = 3, typedPrefixLength = 1, inkStart = 2, inkEnd = 3, inkProgress = 0.4f))
        assertNull(computeInkFillSpan(wordLength = 0, typedPrefixLength = 2, inkStart = 0, inkEnd = 2, inkProgress = 0.2f))
        assertNull(computeInkFillSpan(wordLength = 4, typedPrefixLength = 4, inkStart = 3, inkEnd = 4, inkProgress = 1.0f))

        // Valid advancing ink-fill span.
        assertEquals(3 to 4, computeInkFillSpan(wordLength = 4, typedPrefixLength = 4, inkStart = 3, inkEnd = 4, inkProgress = 0.5f))
        assertEquals(2 to 3, computeInkFillSpan(wordLength = 5, typedPrefixLength = 3, inkStart = 2, inkEnd = 4, inkProgress = 0.25f))
    }
}
