package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class AutocorrectStrengthTest {
    @Test fun defaultThresholdIsTheMiddleAndUnchanged() {
        assertEquals(2, AutocorrectStrength.fromThreshold(4.0f))
        assertEquals(4.0f, AutocorrectStrength.toThreshold(2), 0.0f)
    }

    @Test fun everyLevelRoundTripsAndStrongerMeansLowerThreshold() {
        for(level in 0..AutocorrectStrength.LAST_LEVEL) {
            assertEquals(level, AutocorrectStrength.fromThreshold(AutocorrectStrength.toThreshold(level)))
        }
        val values = (0..AutocorrectStrength.LAST_LEVEL).map { AutocorrectStrength.toThreshold(it) }
        assertEquals(values.sortedDescending(), values)
    }

    @Test fun rawDeveloperValuesMapToNearestLevel() {
        assertEquals(0, AutocorrectStrength.fromThreshold(25.0f))
        assertEquals(2, AutocorrectStrength.fromThreshold(3.4f))
        assertEquals(4, AutocorrectStrength.fromThreshold(0.0f))
        assertEquals(4, AutocorrectStrength.fromThreshold(0.1f))
    }

    @Test fun levelsOutsideTheRangeAreClamped() {
        assertEquals(16.0f, AutocorrectStrength.toThreshold(-1), 0.0f)
        assertEquals(1.0f, AutocorrectStrength.toThreshold(99), 0.0f)
    }
}
