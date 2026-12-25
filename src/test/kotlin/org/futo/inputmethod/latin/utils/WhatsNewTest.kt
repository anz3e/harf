package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewTest {
    @Test fun freshInstallIsNotBothered() =
        assertFalse(WhatsNew.shouldOffer(5, 0, firstInstallTime = 100, lastUpdateTime = 100))

    @Test fun updateIsOfferedUntilSeen() {
        assertTrue(WhatsNew.shouldOffer(5, 0, firstInstallTime = 100, lastUpdateTime = 200))
        assertTrue(WhatsNew.shouldOffer(6, 5, firstInstallTime = 100, lastUpdateTime = 300))
        assertFalse(WhatsNew.shouldOffer(6, 6, firstInstallTime = 100, lastUpdateTime = 300))
    }
}
