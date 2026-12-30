package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpacebarModesTest {
    @Test
    fun aSwipeNoLongerSwitchesLanguage() {
        assertEquals(SpacebarModes.CURSOR, SpacebarModes.swipe(SpacebarModes.LANGUAGE))
        assertEquals(SpacebarModes.OFF, SpacebarModes.swipe(SpacebarModes.OFF))
        assertEquals(SpacebarModes.CURSOR, SpacebarModes.swipe(SpacebarModes.CURSOR))
    }

    @Test
    fun whoeverSwipedForLanguagesGetsThemOnHold() {
        assertEquals(SpacebarModes.CURSOR to SpacebarModes.LANGUAGE,
            SpacebarModes.upgrade(SpacebarModes.LANGUAGE))
        assertNull(SpacebarModes.upgrade(SpacebarModes.CURSOR))
        assertNull(SpacebarModes.upgrade(SpacebarModes.OFF))
    }
}
