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
    fun dissolveAlphasClearOutgoingFastBeforeIncomingPeaks() {
        val (out0, in0) = computeDissolveAlphas(0f)
        assertEquals(1f, out0, 1e-4f)
        assertEquals(0f, in0, 1e-4f)

        val (outMid, inMid) = computeDissolveAlphas(0.40f)
        assertEquals(0f, outMid, 1e-4f)
        assertEquals(0.2f, inMid, 1e-4f)

        val (outEnd, inEnd) = computeDissolveAlphas(1f)
        assertEquals(0f, outEnd, 1e-4f)
        assertEquals(1f, inEnd, 1e-4f)

        // Clamped safely for out-of-range values.
        assertEquals(1f to 0f, computeDissolveAlphas(-0.5f))
        assertEquals(0f to 1f, computeDissolveAlphas(1.5f))
    }

    @Test
    fun burstAndInFlightInterruptionsSnapInsteadOfStrobing() {
        assertTrue(shouldSnapInsteadOfDissolve(elapsedMs = 80L, wasAnimating = false))
        assertTrue(shouldSnapInsteadOfDissolve(elapsedMs = 139L, wasAnimating = false))
        assertTrue(shouldSnapInsteadOfDissolve(elapsedMs = 500L, wasAnimating = true))
        assertFalse(shouldSnapInsteadOfDissolve(elapsedMs = 140L, wasAnimating = false))
        assertFalse(shouldSnapInsteadOfDissolve(elapsedMs = 300L, wasAnimating = false))
    }

    @Test
    fun enhancedSlotsKeepVerbatimOnlyOnAutocorrectCaseInsensitiveAndPinStickySides() {
        val typed = wordInfo("ther", SuggestedWordInfo.KIND_TYPED)
        val there = wordInfo("there")
        val their = wordInfo("their")
        val theres = wordInfo("there's")
        val smile = wordInfo("😊", SuggestedWordInfo.KIND_EMOJI_SUGGESTION)

        // Autocorrect ON: verbatim on Left, autocorrect on Center, runner-up on Right.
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
        val autoSlots = resolveSuggestionSlots(autoLayout, animateSuggestions = true, willAutoCorrect = true)
        assertEquals("ther", autoSlots.left?.mWord)
        assertEquals("there", autoSlots.center?.mWord)
        assertEquals("their", autoSlots.right?.mWord)

        // Case-insensitive verbatim dedup: "samsung" vs "Samsung" does not waste Left.
        val samsungTyped = wordInfo("samsung", SuggestedWordInfo.KIND_TYPED)
        val samsungCap = wordInfo("Samsung")
        val samsungs = wordInfo("samsung's")
        val samsungLayout = SuggestionLayout(
            autocorrectMatch = samsungCap,
            sortedMatches = listOf(samsungs, there),
            emojiMatches = emptyList(),
            verbatimWord = samsungTyped,
            areSuggestionsClueless = false,
            isGestureBatch = false,
            swipePrimaryElement = null,
            presentableSuggestions = listOf(samsungTyped, samsungCap, samsungs, there)
        )
        val samsungSlots = resolveSuggestionSlots(samsungLayout, animateSuggestions = true, willAutoCorrect = true)
        assertEquals("samsung's", samsungSlots.left?.mWord)
        assertEquals("Samsung", samsungSlots.center?.mWord)
        assertEquals("there", samsungSlots.right?.mWord)

        // Autocorrect OFF: verbatim is NOT shown; surviving Right word ("their") stays pinned in Right!
        val nonAutoLayout = SuggestionLayout(
            autocorrectMatch = null,
            sortedMatches = listOf(there, their, theres),
            emojiMatches = emptyList(),
            verbatimWord = typed,
            areSuggestionsClueless = false,
            isGestureBatch = false,
            swipePrimaryElement = null,
            presentableSuggestions = listOf(typed, there, their, theres)
        )
        val stickySlots = resolveSuggestionSlots(
            layout = nonAutoLayout,
            animateSuggestions = true,
            willAutoCorrect = false,
            prevLeftWord = "ther",
            prevRightWord = "their"
        )
        assertEquals("there's", stickySlots.left?.mWord)
        assertEquals("there", stickySlots.center?.mWord)
        assertEquals("their", stickySlots.right?.mWord)

        // Emoji anchors on Right in enhanced mode.
        val emojiSlots = resolveSuggestionSlots(nonAutoLayout.copy(emojiMatches = listOf(smile)), animateSuggestions = true, willAutoCorrect = false)
        assertEquals("their", emojiSlots.left?.mWord)
        assertEquals("there", emojiSlots.center?.mWord)
        assertEquals("😊", emojiSlots.right?.mWord)
    }

    @Test
    fun disabledAnimateSuggestionsRestoresStockFutoSlotLayout() {
        val typed = wordInfo("ther", SuggestedWordInfo.KIND_TYPED)
        val there = wordInfo("there")
        val their = wordInfo("their")
        val smile = wordInfo("😊", SuggestedWordInfo.KIND_EMOJI_SUGGESTION)

        val autoLayout = SuggestionLayout(
            autocorrectMatch = there,
            sortedMatches = listOf(their),
            emojiMatches = listOf(smile),
            verbatimWord = typed,
            areSuggestionsClueless = false,
            isGestureBatch = false,
            swipePrimaryElement = null,
            presentableSuggestions = listOf(typed, there, their)
        )
        val stockSlots = resolveSuggestionSlots(autoLayout, animateSuggestions = false, willAutoCorrect = true)
        assertFalse(stockSlots.isSingleSlot)
        assertEquals("😊", stockSlots.left?.mWord)
        assertEquals("there", stockSlots.center?.mWord)
        assertEquals("ther", stockSlots.right?.mWord)

        val singleStock = resolveSuggestionSlots(
            SuggestionLayout(
                autocorrectMatch = null,
                sortedMatches = emptyList(),
                emojiMatches = emptyList(),
                verbatimWord = typed,
                areSuggestionsClueless = false,
                isGestureBatch = false,
                swipePrimaryElement = null,
                presentableSuggestions = listOf(typed)
            ),
            animateSuggestions = false,
            willAutoCorrect = false
        )
        assertTrue(singleStock.isSingleSlot)
        assertNull(singleStock.left)
        assertEquals("ther", singleStock.center?.mWord)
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
