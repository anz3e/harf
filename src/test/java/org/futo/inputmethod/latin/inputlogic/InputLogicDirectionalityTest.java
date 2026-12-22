package org.futo.inputmethod.latin.inputlogic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InputLogicDirectionalityTest {

    @Test
    public void urduWithTrailingNeutralCharsStaysRtl() {
        assertEquals(Boolean.TRUE, InputLogic.detectStrongDirectionality("سلام ", true));
        assertEquals(Boolean.TRUE, InputLogic.detectStrongDirectionality("سلام، 123 ", true));
        assertEquals(Boolean.TRUE, InputLogic.detectStrongDirectionality("کیا حال ہے؟ ", true));
    }

    @Test
    public void englishWithTrailingNeutralCharsStaysLtr() {
        assertEquals(Boolean.FALSE, InputLogic.detectStrongDirectionality("hello ", true));
        assertEquals(Boolean.FALSE, InputLogic.detectStrongDirectionality("hello, 123! ", true));
    }

    @Test
    public void mixedTextUsesNearestStrongChar() {
        assertEquals(Boolean.TRUE, InputLogic.detectStrongDirectionality("hello سلام ", true));
        assertEquals(Boolean.FALSE, InputLogic.detectStrongDirectionality("سلام hello ", true));
        assertEquals(Boolean.TRUE, InputLogic.detectStrongDirectionality("   سلام hello", false));
        assertEquals(Boolean.FALSE, InputLogic.detectStrongDirectionality("   hello سلام", false));
    }

    @Test
    public void neutralOnlyOrEmptyReturnsNull() {
        assertNull(InputLogic.detectStrongDirectionality(null, true));
        assertNull(InputLogic.detectStrongDirectionality("", true));
        assertNull(InputLogic.detectStrongDirectionality("   123 !?., ", true));
        assertNull(InputLogic.detectStrongDirectionality("   123 !?., ", false));
    }

    @Test
    public void deleteDragStepsTowardPreviousTextInBothDirections() {
        assertTrue(InputLogic.deleteDragUsesCursorLeft(-2, false));
        assertFalse(InputLogic.deleteDragUsesCursorLeft(2, false));
        assertFalse(InputLogic.deleteDragUsesCursorLeft(-2, true));
        assertTrue(InputLogic.deleteDragUsesCursorLeft(2, true));
    }
}
