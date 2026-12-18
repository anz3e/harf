package org.futo.inputmethod.latin.uix

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionBarStateTest {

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
