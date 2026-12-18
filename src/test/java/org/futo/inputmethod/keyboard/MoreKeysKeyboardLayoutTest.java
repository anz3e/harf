package org.futo.inputmethod.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.futo.inputmethod.latin.common.Constants;
import org.junit.Test;

public class MoreKeysKeyboardLayoutTest {

    @Test
    public void twoKeyPopupPlacesActionLeftAndDefaultUnderFinger() {
        // e.g. 'v': [Paste] | [']
        final MoreKeysKeyboard.MoreKeysKeyboardParams params =
                new MoreKeysKeyboard.MoreKeysKeyboardParams();
        params.setSingleLeftActionParameters(2, 5, 100, 100, 1000, 0);

        assertEquals(1, params.mNumRows);
        assertEquals(1, params.mLeftKeys);
        assertEquals(1, params.mRightKeys);
        assertEquals(2, params.mNumColumns);
        assertEquals(0, params.getSingleLeftActionX());
        assertEquals(params.getDefaultKeyCoordX(), params.getSingleLeftNonActionX(0));
        assertTrue(params.getSingleLeftActionX() < params.getDefaultKeyCoordX());
    }

    @Test
    public void multiRowPopupKeepsOnlyActionOnLeftColumn() {
        // e.g. 'a': [SelectAll] | [@] [à] [á] ... (10 keys, max 6 cols -> 1 left + 5 right, 2 rows)
        final MoreKeysKeyboard.MoreKeysKeyboardParams params =
                new MoreKeysKeyboard.MoreKeysKeyboardParams();
        params.setSingleLeftActionParameters(10, 6, 100, 100, 1000, 0);

        assertEquals(2, params.mNumRows);
        assertEquals(1, params.mLeftKeys);
        assertEquals(5, params.mRightKeys);
        assertEquals(6, params.mNumColumns);
        assertEquals(0, params.mTopRowAdjustment);

        final int defaultX = params.getDefaultKeyCoordX();
        assertEquals(100, defaultX);
        assertEquals(0, params.getSingleLeftActionX());
        // Every non-action key across both rows sits at or right of defaultX.
        for (int k = 0; k < 9; k++) {
            final int col = k % params.mRightKeys;
            assertTrue(params.getSingleLeftNonActionX(col) >= defaultX);
        }
        // Bottom row (row 0) has the highest Y coordinate.
        assertTrue(params.getY(0) > params.getY(1));
    }

    @Test
    public void actionKeyCodeRangeRecognizesQuickActionsOnly() {
        assertTrue(MoreKeysKeyboard.isActionKeyCode(Constants.CODE_ACTION_0));
        assertTrue(MoreKeysKeyboard.isActionKeyCode(Constants.CODE_ACTION_MAX));
        assertEquals(false, MoreKeysKeyboard.isActionKeyCode('@'));
        assertEquals(false, MoreKeysKeyboard.isActionKeyCode(Constants.CODE_SPACE));
    }
}
