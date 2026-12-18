package org.futo.inputmethod.latin.inputlogic;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InputLogicTapSnapTest {

    @Test
    public void firstTapFromOutsideWordSnapsToWordEnd() {
        // Text: "hello world" ("hello" is [0, 5], "world" is [6, 11])
        assertTrue(InputLogic.shouldSnapTapToWordEnd(11, 2, 0, 5));
        assertTrue(InputLogic.shouldSnapTapToWordEnd(6, 2, 0, 5));
        assertTrue(InputLogic.shouldSnapTapToWordEnd(0, 8, 6, 11));
        assertTrue(InputLogic.shouldSnapTapToWordEnd(5, 8, 6, 11));
    }

    @Test
    public void secondTapInsideSameWordHonorsExactTapPosition() {
        // After first tap snapped to end of "hello" (5), tapping inside "hello" (2) must not snap.
        assertFalse(InputLogic.shouldSnapTapToWordEnd(5, 2, 0, 5));
        // Adjusting cursor inside "hello" (from 2 to 4) must not snap back to 5.
        assertFalse(InputLogic.shouldSnapTapToWordEnd(2, 4, 0, 5));
        // Tapping inside "hello" from its start (0) must not snap.
        assertFalse(InputLogic.shouldSnapTapToWordEnd(0, 3, 0, 5));
        // Tap already at word boundary never snaps.
        assertFalse(InputLogic.shouldSnapTapToWordEnd(11, 5, 0, 5));
        assertFalse(InputLogic.shouldSnapTapToWordEnd(11, 0, 0, 5));
    }
}
